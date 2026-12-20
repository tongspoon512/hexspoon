package at.petrak.hexcasting.common.casting.actions.spells.domain

import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import java.util.IdentityHashMap
import java.util.UUID

/**
 * Runtime state for 「无量空处」: players are sealed for 30 seconds (darkness, blindness, slowness V
 * and no spellcasting), mobs lose their AI for 60 seconds.
 */
object InfinityVoidField {
    private const val PLAYER_LOCK_TICKS = 30 * 20
    private const val MOB_LOCK_TICKS = 60 * 20

    private class MobLock(
        val level: ServerLevel,
        val id: UUID,
        var endTick: Long,
        val previousNoAi: Boolean,
    )

    private val playerLocks = HashMap<UUID, Long>()
    private val mobLocks = HashMap<UUID, MobLock>()
    private val levelSaves = IdentityHashMap<ServerLevel, SpellFieldSave>()
    private val loadedLevels = IdentityHashMap<ServerLevel, Boolean>()

    private fun now(level: ServerLevel): Long = level.server.overworld().gameTime

    fun apply(level: ServerLevel, entity: LivingEntity) {
        this.ensureLoaded(level)
        val now = now(level)
        if (entity is ServerPlayer) {
            val end = maxOf(this.playerLocks[entity.uuid] ?: 0L, now + PLAYER_LOCK_TICKS)
            this.playerLocks[entity.uuid] = end
            entity.addEffect(MobEffectInstance(MobEffects.DARKNESS, PLAYER_LOCK_TICKS))
            entity.addEffect(MobEffectInstance(MobEffects.BLINDNESS, PLAYER_LOCK_TICKS))
            entity.addEffect(MobEffectInstance(MobEffects.SLOWNESS, PLAYER_LOCK_TICKS, 4))
            this.sync(level)
        } else if (entity is Mob) {
            val existing = this.mobLocks[entity.uuid]
            if (existing != null && existing.level === level) {
                // 重复命中时只延长锁定，保留最初记录的 NoAI 状态
                existing.endTick = maxOf(existing.endTick, now + MOB_LOCK_TICKS)
            } else {
                this.mobLocks[entity.uuid] = MobLock(level, entity.uuid, now + MOB_LOCK_TICKS, entity.isNoAi)
            }
            entity.isNoAi = true
            this.sync(level)
        }
    }

    @JvmStatic
    fun isLocked(player: ServerPlayer): Boolean {
        val level = player.level() as? ServerLevel ?: return false
        this.ensureLoaded(level)
        val end = this.playerLocks[player.uuid] ?: return false
        return end > now(level)
    }

    fun onPlayerDeath(player: ServerPlayer) {
        val level = player.level() as? ServerLevel ?: return
        this.ensureLoaded(level)
        if (this.playerLocks.remove(player.uuid) != null) {
            this.sync(level)
        }
    }

    fun tick(level: ServerLevel) {
        this.ensureLoaded(level)
        val now = now(level)
        var changed = this.playerLocks.entries.removeIf { it.value <= now }

        val iter = this.mobLocks.values.iterator()
        while (iter.hasNext()) {
            val lock = iter.next()
            if (lock.level !== level) {
                continue
            }
            if (now < lock.endTick) {
                // 区块重载后重新施加 NoAI，直到锁定结束
                (lock.level.getEntity(lock.id) as? Mob)?.isNoAi = true
                continue
            }
            val entity = lock.level.getEntity(lock.id)
            if (entity == null) {
                // 区块未加载时无法恢复状态，保留记录等待下次 tick 重试
                continue
            }
            (entity as? Mob)?.isNoAi = lock.previousNoAi
            iter.remove()
            changed = true
        }
        if (changed) {
            this.sync(level)
        }
    }

    fun clear() {
        for (level in this.loadedLevels.keys) {
            this.sync(level)
        }
        for (lock in this.mobLocks.values) {
            (lock.level.getEntity(lock.id) as? Mob)?.isNoAi = lock.previousNoAi
        }
        this.mobLocks.clear()
        this.playerLocks.clear()
        this.levelSaves.clear()
        this.loadedLevels.clear()
    }

    private fun ensureLoaded(level: ServerLevel) {
        if (this.loadedLevels.containsKey(level)) {
            return
        }
        this.loadedLevels[level] = true
        val data = level.dataStorage.get(SpellFieldSave.TYPE) ?: return
        this.levelSaves[level] = data
        for (raw in data.voidLocks) {
            val tag = raw as? CompoundTag ?: continue
            val uuid = runCatching { UUID.fromString(tag.getStringOr("id", "")) }.getOrNull() ?: continue
            val end = tag.getLongOr("end", 0L)
            if (end <= 0L) {
                continue
            }
            when (tag.getStringOr("type", "")) {
                "player" -> {
                    val old = this.playerLocks[uuid]
                    if (old == null || end > old) {
                        this.playerLocks[uuid] = end
                    }
                }
                "mob" -> {
                    if (!this.mobLocks.containsKey(uuid)) {
                        this.mobLocks[uuid] = MobLock(
                            level,
                            uuid,
                            end,
                            tag.getBooleanOr("noai", false)
                        )
                    }
                }
            }
        }
    }

    /** 将当前锁定记录写入该维度的 SavedData，重启后可以继续生效。 */
    private fun sync(level: ServerLevel) {
        val data = this.levelSaves[level] ?: run {
            val storage = level.dataStorage
            val existing = storage.get(SpellFieldSave.TYPE) ?: SpellFieldSave()
            storage.set(SpellFieldSave.TYPE, existing)
            this.levelSaves[level] = existing
            existing
        }
        val list = ListTag()
        for ((uuid, end) in this.playerLocks) {
            if (end <= 0L) continue
            val tag = CompoundTag()
            tag.putString("type", "player")
            tag.putString("id", uuid.toString())
            tag.putLong("end", end)
            list.add(tag)
        }
        for (lock in this.mobLocks.values) {
            if (lock.level !== level) continue
            val tag = CompoundTag()
            tag.putString("type", "mob")
            tag.putString("id", lock.id.toString())
            tag.putLong("end", lock.endTick)
            tag.putBoolean("noai", lock.previousNoAi)
            list.add(tag)
        }
        data.voidLocks = list
        data.setDirty()
    }
}
