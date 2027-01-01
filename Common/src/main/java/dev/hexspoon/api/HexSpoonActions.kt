package dev.hexspoon.api

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import dev.hexspoon.actions.environment.OpBooleanPlane
import dev.hexspoon.actions.spells.OpAdvancedPickup
import dev.hexspoon.actions.spells.OpBarrierShield
import dev.hexspoon.actions.spells.OpClairvoyance
import dev.hexspoon.actions.spells.OpCurseStrike
import dev.hexspoon.actions.spells.OpFallBlock
import dev.hexspoon.actions.spells.OpForLoop
import dev.hexspoon.actions.spells.OpGainExperience
import dev.hexspoon.actions.spells.OpIdleTransfiguration
import dev.hexspoon.actions.spells.OpLifeBreed
import dev.hexspoon.actions.spells.OpLifeExcite
import dev.hexspoon.actions.spells.OpLifeGrow
import dev.hexspoon.actions.spells.OpPickupItem
import dev.hexspoon.actions.spells.OpPsychicShock
import dev.hexspoon.actions.spells.OpSanityBurn
import dev.hexspoon.actions.spells.OpSanityGet
import dev.hexspoon.actions.spells.OpSanityReversal
import dev.hexspoon.actions.spells.OpSanityStabilize
import dev.hexspoon.actions.spells.OpSpawnBezierParticles
import dev.hexspoon.actions.spells.OpSpawnParticles
import dev.hexspoon.actions.spells.OpThreeSunsAdrift
import dev.hexspoon.actions.spells.OpTranspose
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpBaiWuchangStrategy
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpCreateDomain
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpDomainZoneDistillation
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpEuclidPurification
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpHeiWuchangStrategy
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpMahoragaPurification
import at.petrak.hexcasting.common.casting.actions.spells.domain.OpSarielStrategy
import dev.hexspoon.actions.spells.great.OpInfiniteVoid
import dev.hexspoon.HexSpoon
import net.minecraft.resources.Identifier
import java.util.function.BiConsumer

/**
 * HexSpoon 自有的图案集合：领域法术、生活类法术、粒子、拾取、移形换位、无为转变等。
 *
 * 这些图案原本直接注册在 HexCasting 的 `hexcasting:` 命名空间下，拆分后统一改用
 * `hexspoon:` 命名空间，注册时仍写入 HexCasting 的动作注册表。
 */
object HexSpoonActions {
    private val ACTIONS = LinkedHashMap<Identifier, ActionRegistryEntry>()

    @JvmField
    val BOOLEAN_PLANE = make("boolean_plane",
        ActionRegistryEntry(HexPattern.fromAngles("qwqawq", HexDir.EAST), OpBooleanPlane))

    @JvmField
    val FALL_BLOCK = make("fall_block",
        ActionRegistryEntry(HexPattern.fromAngles("qaqqqwaw", HexDir.EAST), OpFallBlock))

    @JvmField
    val SPAWN_PARTICLES = make("spawn_particles",
        ActionRegistryEntry(HexPattern.fromAngles("aedea", HexDir.EAST), OpSpawnParticles))

    @JvmField
    val SPAWN_BEZIER_PARTICLES = make("spawn_bezier_particles",
        ActionRegistryEntry(HexPattern.fromAngles("waeeeeaw", HexDir.EAST), OpSpawnBezierParticles))

    @JvmField
    val LIFE_BREED = make("life/breed",
        ActionRegistryEntry(HexPattern.fromAngles("waqwawwq", HexDir.EAST), OpLifeBreed))

    @JvmField
    val LIFE_GROW = make("life/grow",
        ActionRegistryEntry(HexPattern.fromAngles("awwqwaw", HexDir.EAST), OpLifeGrow))

    @JvmField
    val LIFE_EXCITE = make("life/excite",
        ActionRegistryEntry(HexPattern.fromAngles("awwqwaww", HexDir.EAST), OpLifeExcite))

    @JvmField
    val LIFE_IDLE_TRANSFIGURATION = make("life/idle_transfiguration",
        ActionRegistryEntry(HexPattern.fromAngles("wawqwawwwdwdwawaw", HexDir.EAST),
            OpIdleTransfiguration))

    @JvmField
    val DOMAIN_WIND = make("domain/wind",
        ActionRegistryEntry(HexPattern.fromAngles("wqaawqaw", HexDir.EAST), OpCreateDomain.WIND))

    @JvmField
    val DOMAIN_FIRE = make("domain/fire",
        ActionRegistryEntry(HexPattern.fromAngles("wdaaedwd", HexDir.EAST), OpCreateDomain.FIRE))

    @JvmField
    val DOMAIN_WATER = make("domain/water",
        ActionRegistryEntry(HexPattern.fromAngles("wdaaeeeee", HexDir.EAST), OpCreateDomain.WATER))

    @JvmField
    val DOMAIN_EARTH = make("domain/earth",
        ActionRegistryEntry(HexPattern.fromAngles("wewdeewdd", HexDir.EAST), OpCreateDomain.EARTH))

    @JvmField
    val DOMAIN_EUCLID_PURIFICATION = make("domain/euclid_purification",
        ActionRegistryEntry(HexPattern.fromAngles("aaqwawqq", HexDir.EAST),
            OpEuclidPurification))

    @JvmField
    val DOMAIN_SARIEL_STRATEGY = make("domain/sariel_strategy",
        ActionRegistryEntry(HexPattern.fromAngles("aaqqwaw", HexDir.EAST), OpSarielStrategy))

    @JvmField
    val DOMAIN_HEI_WUCHANG_STRATEGY = make("domain/hei_wuchang_strategy",
        ActionRegistryEntry(HexPattern.fromAngles("wawaw", HexDir.EAST),
            OpHeiWuchangStrategy))

    @JvmField
    val DOMAIN_BAI_WUCHANG_STRATEGY = make("domain/bai_wuchang_strategy",
        ActionRegistryEntry(HexPattern.fromAngles("wdwdw", HexDir.EAST),
            OpBaiWuchangStrategy))

    @JvmField
    val DOMAIN_MAHORAGA_PURIFICATION = make("domain/mahoraga_purification",
        ActionRegistryEntry(HexPattern.fromAngles("aaqqqwwawq", HexDir.EAST),
            OpMahoragaPurification))

    @JvmField
    val DOMAIN_ZONE_DISTILLATION = make("domain/zone_distillation",
        ActionRegistryEntry(HexPattern.fromAngles("aaqqwawa", HexDir.EAST),
            OpDomainZoneDistillation))

    @JvmField
    val SPELLS_TRANSPOSE = make("spells/transpose",
        ActionRegistryEntry(HexPattern.fromAngles("wqaqwqaq", HexDir.EAST), OpTranspose))

    @JvmField
    val INFINITE_VOID = make("infinite_void",
        ActionRegistryEntry(HexPattern.fromAngles("wdwewdwawwaeaw", HexDir.EAST),
            OpInfiniteVoid))

    @JvmField
    val PICKUP_ITEM = make("pickup_item",
        ActionRegistryEntry(HexPattern.fromAngles("deeeedw", HexDir.EAST), OpPickupItem))

    @JvmField
    val GAIN_EXPERIENCE = make("gain_experience",
        ActionRegistryEntry(HexPattern.fromAngles("ddeqede", HexDir.EAST), OpGainExperience))

    @JvmField
    val ADVANCED_PICKUP = make("advanced_pickup",
        ActionRegistryEntry(HexPattern.fromAngles("wadwd", HexDir.EAST), OpAdvancedPickup))

    @JvmField
    val THREE_SUNS_ADRIFT = make("three_suns_adrift",
        ActionRegistryEntry(HexPattern.fromAngles("wdwwwdwwwdwewdwdw", HexDir.WEST),
            OpThreeSunsAdrift()))

    @JvmField
    val FOR_LOOP = make("for_loop",
        ActionRegistryEntry(HexPattern.fromAngles("qaweedwaqqwde", HexDir.SOUTH_WEST),
            OpForLoop))

    @JvmField
    val SANITY_GET = make("sanity_get",
        ActionRegistryEntry(HexPattern.fromAngles("qawqwd", HexDir.EAST), OpSanityGet))

    @JvmField
    val SANITY_STABILIZE = make("sanity_stabilize",
        ActionRegistryEntry(HexPattern.fromAngles("qwdwaq", HexDir.EAST), OpSanityStabilize))

    @JvmField
    val CLAIRVOYANCE = make("clairvoyance",
        ActionRegistryEntry(HexPattern.fromAngles("awdqwq", HexDir.EAST), OpClairvoyance))

    @JvmField
    val PSYCHIC_SHOCK = make("psychic_shock",
        ActionRegistryEntry(HexPattern.fromAngles("dwqawq", HexDir.EAST), OpPsychicShock))

    @JvmField
    val BARRIER_SHIELD = make("barrier_shield",
        ActionRegistryEntry(HexPattern.fromAngles("wqawdq", HexDir.EAST), OpBarrierShield))

    @JvmField
    val CURSE_STRIKE = make("curse_strike",
        ActionRegistryEntry(HexPattern.fromAngles("ddqdqdqdqdqdew", HexDir.WEST), OpCurseStrike))

    @JvmField
    val SANITY_BURN = make("sanity_burn",
        ActionRegistryEntry(HexPattern.fromAngles("aqwqqew", HexDir.WEST), OpSanityBurn))

    @JvmField
    val SANITY_REVERSAL = make("sanity_reversal",
        ActionRegistryEntry(HexPattern.fromAngles("ewaddwa", HexDir.EAST), OpSanityReversal))

    private fun make(name: String, entry: ActionRegistryEntry): ActionRegistryEntry {
        val old = ACTIONS.put(HexSpoon.id(name), entry)
        require(old == null) { "Duplicate hexspoon action id $name" }
        return entry
    }

    @JvmStatic
    fun register(r: BiConsumer<ActionRegistryEntry, Identifier>) {
        for (entry in ACTIONS.entries) {
            r.accept(entry.value, entry.key)
        }
    }
}
