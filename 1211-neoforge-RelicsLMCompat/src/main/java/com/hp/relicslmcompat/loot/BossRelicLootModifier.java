package com.hp.relicslmcompat.loot;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.init.RLMItems;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.function.Supplier;

/**
 * 传奇怪物 12 位定位之眼 Boss 专属遗物战利品注入器。
 * 精确匹配 legendary_monsters:entities/<boss> 战利品表，不污染普通箱子战利品池。
 */
public class BossRelicLootModifier extends LootModifier {
    public static final MapCodec<BossRelicLootModifier> CODEC = RecordCodecBuilder.mapCodec(inst ->
            codecStart(inst).apply(inst, BossRelicLootModifier::new));

    private static final String LM_NAMESPACE = "legendary_monsters";
    private static final String ENTITY_TABLE_PREFIX = "entities/";

    private static final Map<String, Supplier<? extends Item>> BOSS_RELIC_MAP = Map.ofEntries(
            Map.entry("cloud_golem", RLMItems.CUMULUS_CORE),
            Map.entry("frostbitten_golem", RLMItems.PERMAFROST_HEART),
            Map.entry("ancient_guardian", RLMItems.ABYSSAL_ANCHOR_PENDANT),
            Map.entry("overgrown_colossus", RLMItems.OVERGROWN_CROWN),
            Map.entry("dune_sentinel", RLMItems.SANDSTORM_CENSER),
            Map.entry("skeletosaurus", RLMItems.PRIMAL_BONE_BRACER),
            Map.entry("lava_eater", RLMItems.MAGMA_MAW_CHARM),
            Map.entry("withered_abomination", RLMItems.WITHERED_RIBCAGE),
            Map.entry("posessed_paladin", RLMItems.OATHBREAKER_EMBLEM),
            Map.entry("shulker_mimic", RLMItems.MIMIC_CARAPACE),
            Map.entry("endersent", RLMItems.CHORUS_BLINK_RING),
            Map.entry("the_obliterator", RLMItems.OBLITERATION_SINGULARITY)
    );

    public BossRelicLootModifier(LootItemCondition[] conditionsIn) {
        super(conditionsIn);
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(@NotNull ObjectArrayList<ItemStack> generatedLoot, @NotNull LootContext context) {
        if (!RLMConfig.ENABLE_BOSS_DROPS.get()) {
            return generatedLoot;
        }

        ResourceLocation tableId = context.getQueriedLootTableId();
        if (!LM_NAMESPACE.equals(tableId.getNamespace())) {
            return generatedLoot;
        }

        String path = tableId.getPath();
        if (!path.startsWith(ENTITY_TABLE_PREFIX)) {
            return generatedLoot;
        }

        String bossId = path.substring(ENTITY_TABLE_PREFIX.length());
        Supplier<? extends Item> relicSupplier = BOSS_RELIC_MAP.get(bossId);
        if (relicSupplier == null) {
            return generatedLoot;
        }

        if (RLMConfig.REQUIRE_PLAYER_KILL.get() && !isPlayerKill(context)) {
            return generatedLoot;
        }

        double chance = RLMConfig.getDropChance(bossId);
        if (chance <= 0.0D) {
            return generatedLoot;
        }

        if (chance >= 1.0D || context.getRandom().nextDouble() < chance) {
            generatedLoot.add(new ItemStack(relicSupplier.get()));
        }

        return generatedLoot;
    }

    /**
     * 判断本次击杀是否由玩家（含玩家驯服生物或玩家造成的延迟/间接伤害）完成。
     */
    private static boolean isPlayerKill(LootContext context) {
        if (context.hasParam(LootContextParams.LAST_DAMAGE_PLAYER) && context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER) != null) {
            return true;
        }
        Entity attacker = context.getParamOrNull(LootContextParams.ATTACKING_ENTITY);
        if (attacker instanceof Player) {
            return true;
        }
        if (attacker instanceof TamableAnimal pet && pet.getOwner() instanceof Player) {
            return true;
        }
        return false;
    }

    @Override
    public @NotNull MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
