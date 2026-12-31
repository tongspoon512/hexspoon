package at.petrak.hexcasting.common.casting.actions.spells.domain

import at.petrak.hexcasting.api.casting.area.AreaShape
import at.petrak.hexcasting.api.casting.area.DomainMediaSource
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory
import java.util.IdentityHashMap
import java.util.UUID

/**
 * Server-side registry of all active domains.
 *
 * Domains are mirrored into [SpellFieldSave] so leaving and re-entering a world keeps them alive.
 */
object AreaField {
    const val RELEASE_INTERVAL = 3
    const val MAX_OPS_PER_RELEASE = 1000
    const val MAX_STACK_SIZE = 128

    private val LOGGER = LoggerFactory.getLogger("HexSpoon/Domain")

    /** 恩怨记录的有效期：30 分钟。 */
    private const val GRUDGE_WINDOW_MS = 30L * 60L * 1000L

    class DomainInstance(
        val id: UUID,
        val level: ServerLevel,
        val ownerId: UUID,
        val shape: AreaShape,
    ) {
        var spells: List<Iota> = emptyList()
        var active: Boolean = false
        var cooldown: Int = 0

        /** 绑定到该领域的媒质源栈：栈顶生效，解绑后自动回退到上一个源。 */
        val mediaSources = ArrayDeque<DomainMediaSource>()
        val mediaSource: DomainMediaSource? get() = this.mediaSources.lastOrNull()

        fun getCaster(): ServerPlayer? {
            val player = this.level.server.playerList.getPlayer(this.ownerId) ?: return null
            return if (player.level() === this.level) player else null
        }
    }

    private val domains = LinkedHashMap<UUID, DomainInstance>()

    /** 恩怨记录：被抹除领域的玩家 → 抹除者与发生时间。 */
    private data class Grudge(val attacker: UUID, val time: Long)

    private val grudges = HashMap<UUID, Grudge>()

    /** 上次清扫过期恩怨记录的时间，避免长期运行时 grudges 无限增长。 */
    private var lastGrudgeSweep: Long = 0L

    private fun recordGrudge(attacker: UUID, victim: UUID) {
        if (attacker == victim) {
            return
        }
        this.grudges[victim] = Grudge(attacker, System.currentTimeMillis())
    }

    /** 击杀者是否抹除过死者的领域；命中后消耗记录，供「新宿决战」判定。 */
    fun consumeGrudge(victim: UUID, killer: UUID): Boolean {
        val grudge = this.grudges[victim] ?: return false
        if (System.currentTimeMillis() - grudge.time > GRUDGE_WINDOW_MS) {
            this.grudges.remove(victim)
            return false
        }
        if (grudge.attacker != killer) {
            return false
        }
        this.grudges.remove(victim)
        return true
    }

    /** Sources that tried to bind to a domain before it was restored from disk. */
    private val pendingSources = HashMap<UUID, MutableList<DomainMediaSource>>()
    private val levelSaves = IdentityHashMap<ServerLevel, SpellFieldSave>()
    private val loadedLevels = IdentityHashMap<ServerLevel, Boolean>()

    fun create(level: ServerLevel, ownerId: UUID, shape: AreaShape): UUID {
        this.ensureLoaded(level)
        val id = UUID.randomUUID()
        val domain = DomainInstance(id, level, ownerId, shape)
        this.domains[id] = domain
        this.attachPendingSources(domain)
        this.resolveOverlaps(id)
        this.sync(level)
        return id
    }

    /**
     * 领域重叠裁决：同一重叠簇内保留运行咒术列表最长的领域；
     * 列表等长时随机保留一个，其余全部抹除。
     */
    fun resolveOverlaps(seedId: UUID) {
        val seed = this.domains[seedId] ?: return
        val level = seed.level
        val cluster = LinkedHashSet<UUID>()
        cluster.add(seedId)
        val queue = ArrayDeque<UUID>()
        queue.add(seedId)
        // 用相交关系求传递闭包，避免 A-B、B-C 重叠时只处理一部分
        while (queue.isNotEmpty()) {
            val current = this.domains[queue.removeFirst()] ?: continue
            for (other in this.domains.values) {
                if (other.level !== level || other.id in cluster) {
                    continue
                }
                if (current.shape.intersects(other.shape)) {
                    cluster.add(other.id)
                    queue.add(other.id)
                }
            }
        }
        if (cluster.size <= 1) {
            return
        }
        val members = cluster.mapNotNull { this.domains[it] }
        val longest = members.maxOf { it.spells.size }
        val winners = members.filter { it.spells.size == longest }
        val keeper = if (winners.size == 1) winners.first() else winners.random()
        for (domain in members) {
            if (domain.id == keeper.id) {
                continue
            }
            this.domains.remove(domain.id)
            this.closeSources(domain)
            this.recordGrudge(keeper.ownerId, domain.ownerId)
            dev.hexspoon.sanity.SanityManager.onDomainDispelled(level, domain.ownerId, keeper.ownerId)
        }
        this.sync(level)
    }

    /** 该形状是否与已有领域重叠，且对方已经拥有非空的咒术列表（新领域必然会被抹除）。 */
    fun overlapsLongerDomain(level: ServerLevel, shape: AreaShape): Boolean {
        this.ensureLoaded(level)
        return this.domains.values.any {
            it.level === level && it.spells.isNotEmpty() && it.shape.intersects(shape)
        }
    }

    fun get(id: UUID): DomainInstance? {
        return this.domains[id]
    }

    /** The first domain on this level that contains the given point. */
    fun findContaining(level: ServerLevel, point: Vec3): DomainInstance? {
        this.ensureLoaded(level)
        return this.domains.values.firstOrNull { it.level === level && it.shape.contains(point) }
    }

    /** 该玩家拥有的、包含指定点的领域；用于把领域视为玩家的额外施法范围。 */
    fun findOwnedContaining(level: ServerLevel, ownerId: UUID, point: Vec3): DomainInstance? {
        this.ensureLoaded(level)
        return this.domains.values.firstOrNull {
            it.level === level && it.ownerId == ownerId && it.shape.contains(point)
        }
    }

    /** 该玩家以外的、包含指定点的领域；用于理智系统判断是否身处他人领域。 */
    fun findForeignContaining(level: ServerLevel, point: Vec3, viewerId: UUID): DomainInstance? {
        this.ensureLoaded(level)
        return this.domains.values.firstOrNull {
            it.level === level && it.ownerId != viewerId && it.shape.contains(point)
        }
    }

    fun remove(id: UUID, actorId: UUID? = null) {
        val domain = this.domains[id] ?: return
        // 只允许领域主人移除，防止持有领域 iota 的其他玩家接管/销毁领域
        if (actorId != null && domain.ownerId != actorId) {
            return
        }
        this.domains.remove(id)
        this.closeSources(domain)
        this.sync(domain.level)
    }

    fun setSpells(id: UUID, spells: List<Iota>, actorId: UUID? = null): Boolean {
        val domain = this.domains[id] ?: return false
        if (actorId != null && domain.ownerId != actorId) {
            return false
        }
        domain.spells = spells.toList()
        this.resolveOverlaps(id)
        this.sync(domain.level)
        return true
    }

    fun setActive(id: UUID, active: Boolean, actorId: UUID? = null): Boolean {
        val domain = this.domains[id] ?: return false
        if (actorId != null && domain.ownerId != actorId) {
            return false
        }
        domain.active = active
        this.sync(domain.level)
        return true
    }

    fun bind(id: UUID, source: DomainMediaSource) {
        val domain = this.domains[id]
        if (domain == null) {
            val list = this.pendingSources.getOrPut(id) { ArrayList() }
            if (!list.contains(source)) {
                list.add(source)
            }
            return
        }
        val previous = domain.mediaSources.lastOrNull()
        if (previous === source) {
            return
        }
        // 新核心替换当前源时先移除并通知旧源清理绑定，再把新源压到栈顶
        if (previous != null) {
            domain.mediaSources.remove(previous)
            runCatching { previous.onDomainClosed() }
        }
        domain.mediaSources.remove(source)
        domain.mediaSources.addLast(source)
    }

    fun unbind(id: UUID?, source: DomainMediaSource) {
        if (id == null) {
            return
        }
        val pending = this.pendingSources[id]
        if (pending != null) {
            pending.remove(source)
            if (pending.isEmpty()) {
                this.pendingSources.remove(id)
            }
        }
        val domain = this.domains[id] ?: return
        // 移除后若还有更早的源，mediaSource 会自动回退到新的栈顶
        domain.mediaSources.remove(source)
    }

    fun onOwnerDeath(player: ServerPlayer) {
        val affectedLevels = LinkedHashSet<ServerLevel>()
        val iter = this.domains.values.iterator()
        while (iter.hasNext()) {
            val domain = iter.next()
            if (domain.ownerId == player.uuid) {
                iter.remove()
                this.closeSources(domain)
                affectedLevels.add(domain.level)
            }
        }
        // 循环结束后每个受影响维度只同步一次，避免大量领域同时死亡时重复写盘
        for (level in affectedLevels) {
            this.sync(level)
        }
    }

    fun tick(level: ServerLevel) {
        this.ensureLoaded(level)
        val now = System.currentTimeMillis()
        if (now - this.lastGrudgeSweep >= GRUDGE_WINDOW_MS) {
            this.lastGrudgeSweep = now
            val iter = this.grudges.values.iterator()
            while (iter.hasNext()) {
                if (now - iter.next().time > GRUDGE_WINDOW_MS) {
                    iter.remove()
                }
            }
        }
        if (this.domains.isEmpty()) {
            return
        }
        for (domain in this.domains.values.toList()) {
            // 快照中的领域可能已被其他法术/重叠裁决删除，执行前重新确认仍是同一个实例
            if (this.domains[domain.id] !== domain) {
                continue
            }
            if (domain.level !== level) {
                continue
            }
            // 领域轮廓一直渲染，即使暂停或还没绑定咒术
            if (level.gameTime % 20L == 0L) {
                DomainVisuals.draw(level, domain.shape)
            }
            if (domain.cooldown > 0) {
                domain.cooldown--
                continue
            }
            if (!domain.active || domain.spells.isEmpty()) {
                continue
            }
            if (domain.mediaSource == null && domain.getCaster() == null) {
                continue
            }
            domain.cooldown = RELEASE_INTERVAL - 1
            try {
                val vm = CastingVM(CastingImage(), DomainCastEnv(domain))
                vm.queueExecuteAndWrapIotas(domain.spells, level)
            } catch (t: Throwable) {
                // 定时领域施法中的异常（包括极端嵌套导致的 Error）不得逃出服务端 tick
                LOGGER.error("Domain {} failed to cast its spell list", domain.id, t)
            }
        }
    }

    fun clear() {
        for (level in this.domains.values.map { it.level }.distinct()) {
            this.sync(level)
        }
        this.pendingSources.clear()
        this.grudges.clear()
        // 停服只清理内存，不调用 onDomainClosed()：该方法会修改领域咒核的持久化状态，
        // 重启后领域咒核应按已保存的 domainId 重新绑定。
        for (domain in this.domains.values) {
            domain.mediaSources.clear()
        }
        this.domains.clear()
        this.levelSaves.clear()
        this.loadedLevels.clear()
    }

    /** 关闭领域时通知所有绑定过的媒质源，确保每个核心都清理自己的绑定。 */
    private fun closeSources(domain: DomainInstance) {
        val sources = domain.mediaSources.toList()
        domain.mediaSources.clear()
        for (source in sources) {
            runCatching { source.onDomainClosed() }
        }
    }

    private fun attachPendingSources(domain: DomainInstance) {
        val pending = this.pendingSources.remove(domain.id) ?: return
        // 绑定恢复前可能有多个核心在等待，全部按顺序压入源栈
        for (source in pending) {
            domain.mediaSources.remove(source)
            domain.mediaSources.addLast(source)
        }
    }

    private fun ensureLoaded(level: ServerLevel) {
        if (this.loadedLevels.containsKey(level)) {
            return
        }
        this.loadedLevels[level] = true
        val data = level.dataStorage.get(SpellFieldSave.TYPE) ?: return
        this.levelSaves[level] = data
        for (raw in data.domains) {
            val tag = raw as? CompoundTag ?: continue
            val domain = this.loadDomain(level, tag) ?: continue
            this.domains[domain.id] = domain
            this.attachPendingSources(domain)
        }
    }

    private fun loadDomain(level: ServerLevel, tag: CompoundTag): DomainInstance? {
        val id = runCatching { UUID.fromString(tag.getStringOr("id", "")) }.getOrNull() ?: return null
        val owner = runCatching { UUID.fromString(tag.getStringOr("owner", "")) }.getOrNull() ?: return null
        val shape = try {
            AreaShape.deserialize(tag.getCompoundOrEmpty("shape"))
        } catch (ignored: IllegalArgumentException) {
            return null
        }
        val domain = DomainInstance(id, level, owner, shape)
        domain.active = tag.getBooleanOr("active", false)
        val spellsTag = tag.getListOrEmpty("spells")
        if (!spellsTag.isEmpty) {
            domain.spells = HexIotaTypes.LIST.deserialize(spellsTag, level)?.list?.toList() ?: emptyList()
        }
        return domain
    }

    /** Writes this level's domains into its saved data; called whenever they change. */
    private fun sync(level: ServerLevel) {
        val data = this.levelSaves[level] ?: run {
            val storage = level.dataStorage
            val existing = storage.get(SpellFieldSave.TYPE) ?: SpellFieldSave()
            storage.set(SpellFieldSave.TYPE, existing)
            this.levelSaves[level] = existing
            existing
        }
        val list = ListTag()
        for (domain in this.domains.values) {
            if (domain.level !== level) {
                continue
            }
            val tag = CompoundTag()
            tag.putString("id", domain.id.toString())
            tag.putString("owner", domain.ownerId.toString())
            tag.put("shape", domain.shape.serialize())
            tag.putBoolean("active", domain.active)
            if (domain.spells.isNotEmpty()) {
                tag.put("spells", ListIota(domain.spells).serialize())
            }
            list.add(tag)
        }
        data.domains = list
        data.setDirty()
    }
}
