package ChimeraMonsters;

import ChimeraMonsters.modifiers.Modifier;
import ChimeraMonsters.modifiers.groups.AbstractMonsterGroupModifier;
import ChimeraMonsters.modifiers.groups.addon.AbstractAddonModifier;
import ChimeraMonsters.modifiers.groups.curated.AbstractCuratedModifier;
import ChimeraMonsters.modifiers.groups.themed.AbstractThemedModifier;
import ChimeraMonsters.modifiers.groups.themed.SimpleThemedModifier;
import ChimeraMonsters.modifiers.monsters.AbstractMonsterModifier;
import ChimeraMonsters.patches.MonsterFields;
import ChimeraMonsters.patches.MonsterGroupFields;
import ChimeraMonsters.powers.ModifierExplainerPower;
import ChimeraMonsters.ui.TopPanelExplainer;
import ChimeraMonsters.util.RewardHelper;
import ChimeraMonsters.util.Wiz;
import ChimeraMonsters.util.compat.SpirePeopleCompat;
import ChimeraMonsters.util.StateData;
import basemod.BaseMod;
import basemod.abstracts.CustomSavable;
import basemod.patches.com.megacrit.cardcrawl.helpers.TopPanel.TopPanelHelper;
import com.evacipated.cardcrawl.modthespire.Loader;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;
import com.megacrit.cardcrawl.rooms.AbstractRoom;

import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ChimeraMonstersController {
    //Mod Lists
    public static final HashMap<Modifier.ModifierRarity, ArrayList<AbstractMonsterModifier>> monsterMods = new HashMap<>();
    public static final HashMap<Modifier.ModifierRarity, ArrayList<AbstractThemedModifier>> themedMods = new HashMap<>();
    public static final HashMap<Modifier.ModifierRarity, ArrayList<AbstractCuratedModifier>> curatedMods = new HashMap<>();
    public static final HashMap<Modifier.ModifierRarity, ArrayList<AbstractAddonModifier>> addonMods = new HashMap<>();
    public static final HashMap<String, Modifier<?>> modifierMap = new HashMap<>();

    public static RunState state;
    public static TopPanelExplainer explainer;
    public static boolean explainerPresent;

    public static class RunState {
        public static final String SAVE_KEY = ChimeraMonstersMod.makeID(RunState.class.getSimpleName());
        public StateData<String> killedMonsters = new StateData<>();
        public StateData<String> seenGroupModifiers = new StateData<>();
        public StateData<String> seenMonsterModifiers = new StateData<>();

        public void clearRunState() {
            for (Field field : RunState.class.getFields()) {
                try {
                    Object o = field.get(this);
                    if (o instanceof StateData) {
                        ((StateData<?>) o).clear();
                    }
                } catch (IllegalAccessException ignored) {}
            }
        }

        public void clearActState() {
            for (Field field : RunState.class.getFields()) {
                try {
                    Object o = field.get(this);
                    if (o instanceof StateData) {
                        ((StateData<?>) o).clearThisAct();
                    }
                } catch (IllegalAccessException ignored) {}
            }
        }
    }

    public static void init() {
        state = new RunState();
        explainer = new TopPanelExplainer();
        BaseMod.addSaveField(RunState.SAVE_KEY, new CustomSavable<RunState>() {
            @Override
            public RunState onSave() {
                return state;
            }

            @Override
            public void onLoad(RunState runState) {
                if (runState == null) return;
                state = runState;
            }
        });
    }

    public static void onActStart() {
        state.clearActState();
    }

    public static void postDeath() {
        state.clearRunState();
    }

    public static void postBattle(AbstractRoom room) {
        for (AbstractMonsterGroupModifier mod : MonsterGroupFields.receivedModifiers.get(room.monsters)) {
            state.seenGroupModifiers.add(mod.identifier());
        }

        for (AbstractMonster monster : room.monsters.monsters) {
            for (AbstractMonsterModifier mod : MonsterFields.receivedModifiers.get(monster)) {
                state.seenMonsterModifiers.add(mod.identifier());
            }
            if (monster.isDead || monster.isDying) {
                state.killedMonsters.add(monster.id);
            }
        }
    }

    public static void applyModifier(AbstractMonster monster, AbstractMonsterModifier mod) {
        AbstractMonsterModifier copy = mod.makeCopy();
        if (CardCrawlGame.isInARun()) {
            copy.applyTo(monster);
            if (ChimeraMonstersConfig.BoolSetting.ENABLE_TOOLTIPS.getVal()) {
                monster.powers.add(new ModifierExplainerPower(monster, copy.getModifierName(), copy.getModifierDescription()));
            }
            if (!explainerPresent) {
                TopPanelHelper.topPanelGroup.addPanelItem(explainer);
                explainerPresent = true;
            }
        }
        changeName(monster, copy.modifyName(monster));
        MonsterFields.receivedModifiers.get(monster).add(copy);
    }

    public static void applyModifier(MonsterGroup group, AbstractMonsterGroupModifier mod) {
        AbstractMonsterGroupModifier copy = mod.makeCopy();
        if (CardCrawlGame.isInARun()) {
            copy.applyTo(group);
            if (!explainerPresent) {
                TopPanelHelper.topPanelGroup.addPanelItem(explainer);
                explainerPresent = true;
            }
        }

        String fightName = MonsterGroupFields.fightName.get(group);
        String modName = copy.getModifierName();
        if (fightName.isEmpty()) {
            MonsterGroupFields.fightName.set(group, modName);
        } else {
            MonsterGroupFields.fightName.set(group, fightName + " & " + modName);
        }
        MonsterGroupFields.receivedModifiers.get(group).add(copy);
    }

    public static void changeName(AbstractMonster monster, String name) {
        monster.name = name;
        if (Loader.isModLoaded("SpirePeople")) {
            SpirePeopleCompat.fixName(monster);
        }
    }

    public static List<Modifier<?>> currentCombatModifiers() {
        List<Modifier<?>> mods = new ArrayList<>();
        if (Wiz.isInCombat()) {
            mods.addAll(MonsterGroupFields.receivedModifiers.get(AbstractDungeon.getMonsters()));
            Wiz.forAllMonstersLiving(mon ->
                    mods.addAll(MonsterFields.receivedModifiers.get(mon)
                            .stream().filter(check ->
                                    mods.stream().noneMatch(mod ->
                                            mod.getClass() == check.getClass()))
                            .collect(Collectors.toList())));
        }
        return mods;
    }

    public static boolean canReceiveModifier(AbstractMonster monster, MonsterGroup context) {
        if (getValidMonsterModsOfRarity(monster, context, Modifier.ModifierRarity.COMMON).findAny().isPresent()) {
            return true;
        }
        if (getValidMonsterModsOfRarity(monster, context, Modifier.ModifierRarity.UNCOMMON).findAny().isPresent()) {
            return true;
        }
        if (getValidMonsterModsOfRarity(monster, context, Modifier.ModifierRarity.RARE).findAny().isPresent()) {
            return true;
        }
        return false;
    }

    public static boolean canReceiveModifier(MonsterGroup group) {
        if (getValidThemedModsOfRarity(group, Modifier.ModifierRarity.COMMON).findAny().isPresent()) {
            return true;
        }
        if (getValidThemedModsOfRarity(group, Modifier.ModifierRarity.UNCOMMON).findAny().isPresent()) {
            return true;
        }
        if (getValidThemedModsOfRarity(group, Modifier.ModifierRarity.RARE).findAny().isPresent()) {
            return true;
        }
        return false;
    }

    public static boolean isValid(AbstractMonsterModifier mod, AbstractMonster mon, MonsterGroup ctx) {
        if (!mod.canApplyTo(mon, ctx)) {
            return false;
        }

        int repeatState = ChimeraMonstersConfig.IntSetting.REPEAT_MODIFIER_STATE.getVal();
        if (repeatState == 1) {
            return !state.seenMonsterModifiers.containsThisAct(mod.identifier());
        } else if (repeatState == 2) {
            return !state.seenMonsterModifiers.contains(mod.identifier());
        }
        return true;
    }

    public static boolean isValid(AbstractMonsterGroupModifier mod, MonsterGroup ctx) {
        if (!mod.canApplyTo(ctx)) {
            return false;
        }
        
        int repeatState = ChimeraMonstersConfig.IntSetting.REPEAT_GROUP_MOD_STATE.getVal();
        if (repeatState == 1) {
            return !state.seenGroupModifiers.containsThisAct(mod.identifier());
        } else if (repeatState == 2) {
            return !state.seenGroupModifiers.contains(mod.identifier());
        }
        return true;
    }

    public static Stream<AbstractMonsterModifier> getMonsterMods() {
        return monsterMods.values().stream().flatMap(Collection::stream).filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractMonsterModifier> getValidMonsterMods(AbstractMonster mon, MonsterGroup context) {
        return getMonsterMods().filter(mod -> isValid(mod, mon, context));
    }

    public static Stream<AbstractMonsterModifier> getMonsterModsOfRarity(Modifier.ModifierRarity rarity) {
        return monsterMods.get(rarity).stream().filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractMonsterModifier> getValidMonsterModsOfRarity(AbstractMonster mon, MonsterGroup context, Modifier.ModifierRarity rarity) {
        return getMonsterModsOfRarity(rarity).filter(mod -> isValid(mod, mon, context));
    }

    public static Stream<AbstractThemedModifier> getThemedMods() {
        return themedMods.values().stream().flatMap(Collection::stream).filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractThemedModifier> getValidThemedMods(MonsterGroup group) {
        return getThemedMods().filter(mod -> isValid(mod, group));
    }

    public static Stream<AbstractThemedModifier> getThemedModsOfRarity(Modifier.ModifierRarity rarity) {
        return themedMods.get(rarity).stream().filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractThemedModifier> getValidThemedModsOfRarity(MonsterGroup group, Modifier.ModifierRarity rarity) {
        return getThemedModsOfRarity(rarity).filter(mod -> isValid(mod, group));
    }

    public static Stream<AbstractCuratedModifier> getCuratedMods() {
        return curatedMods.values().stream().flatMap(Collection::stream).filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractCuratedModifier> getValidCuratedMods(MonsterGroup group) {
        return getCuratedMods().filter(mod -> isValid(mod, group));
    }

    public static Stream<AbstractCuratedModifier> getCuratedModsOfRarity(Modifier.ModifierRarity rarity) {
        return curatedMods.get(rarity).stream().filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractCuratedModifier> getValidCuratedModsOfRarity(MonsterGroup group, Modifier.ModifierRarity rarity) {
        return getCuratedModsOfRarity(rarity).filter(mod -> isValid(mod, group));
    }

    public static Stream<AbstractAddonModifier> getAddonMods() {
        return addonMods.values().stream().flatMap(Collection::stream).filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractAddonModifier> getValidAddonMods(MonsterGroup group) {
        return getAddonMods().filter(mod -> isValid(mod, group));
    }

    public static Stream<AbstractAddonModifier> getAddonModsOfRarity(Modifier.ModifierRarity rarity) {
        return addonMods.get(rarity).stream().filter(ChimeraMonstersConfig::isModifierEnabled);
    }

    public static Stream<AbstractAddonModifier> getValidAddonModsOfRarity(MonsterGroup group, Modifier.ModifierRarity rarity) {
        return getAddonModsOfRarity(rarity).filter(mod -> isValid(mod, group));
    }

    public static void handleRegistry(Modifier<?> modifier) {
        if (!modifier.identifier().isEmpty()) {
            modifierMap.put(modifier.identifier(), modifier);
        } else {
            ChimeraMonstersMod.logger.warn("Modifier "+ modifier +" does not set an identifier, Chimera Monsters can not add this mod via console commands!");
        }
        if (modifier instanceof AbstractMonsterModifier) {
            if (!monsterMods.containsKey(modifier.getModRarity())) {
                monsterMods.put(modifier.getModRarity(), new ArrayList<>());
            }
            monsterMods.get(modifier.getModRarity()).add((AbstractMonsterModifier) modifier);
            if (modifier instanceof SimpleThemedModifier) {
                ((SimpleThemedModifier) modifier).registerThemed();
            }
        } else if (modifier instanceof AbstractThemedModifier) {
            if (!themedMods.containsKey(modifier.getModRarity())) {
                themedMods.put(modifier.getModRarity(), new ArrayList<>());
            }
            themedMods.get(modifier.getModRarity()).add((AbstractThemedModifier) modifier);
        } else if (modifier instanceof AbstractCuratedModifier) {
            if (!curatedMods.containsKey(modifier.getModRarity())) {
                curatedMods.put(modifier.getModRarity(), new ArrayList<>());
            }
            curatedMods.get(modifier.getModRarity()).add((AbstractCuratedModifier) modifier);
        } else if (modifier instanceof AbstractAddonModifier) {
            if (!addonMods.containsKey(modifier.getModRarity())) {
                addonMods.put(modifier.getModRarity(), new ArrayList<>());
            }
            addonMods.get(modifier.getModRarity()).add((AbstractAddonModifier) modifier);
        }
        if (modifier instanceof RewardHelper) {
            ((RewardHelper) modifier).registerReward();
        }
    }
}
