package ChimeraMonsters.modifiers.groups.addon;

import ChimeraMonsters.ChimeraMonstersController;
import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.modifiers.monsters.special.GhostMod;
import ChimeraMonsters.util.MonsterSpawnHelper;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;
import com.megacrit.cardcrawl.monsters.exordium.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

public class GhostOfMonsterPast extends AbstractAddonModifier {
    public static final String ID = ChimeraMonstersMod.makeID(GhostOfMonsterPast.class.getSimpleName());
    public static final Map<String, BiFunction<Float, Float, AbstractMonster>> ghosts = new HashMap<>();

    static {
        ghosts.put(LouseNormal.ID, LouseNormal::new);
        ghosts.put(LouseDefensive.ID, LouseDefensive::new);
        ghosts.put(AcidSlime_S.ID, (x,y) -> new AcidSlime_S(x, y, 0));
        ghosts.put(SpikeSlime_S.ID, (x,y) -> new SpikeSlime_S(x, y, 0));
        ghosts.put(GremlinWarrior.ID, GremlinWarrior::new);
        ghosts.put(GremlinTsundere.ID, GremlinTsundere::new);
        //ghosts.put(GremlinWizard.ID, GremlinWizard::new); // Might not be reasonable
        ghosts.put(GremlinThief.ID, GremlinThief::new);
        ghosts.put(GremlinFat.ID, GremlinFat::new);
        ghosts.put(FungiBeast.ID, FungiBeast::new);
    }

    public GhostOfMonsterPast() {
        super(ID);
    }

    @Override
    public ModifierRarity getModRarity() {
        return ModifierRarity.UNCOMMON;
    }

    @Override
    protected boolean validGroup(MonsterGroup group) {
        if (group == null) {
            return true;
        }
        return actAtLeast(2) && checkContext(group, noElitesOrBosses) && ChimeraMonstersController.state.killedMonsters.runData.stream().anyMatch(ghosts::containsKey);
    }

    @Override
    public void applyTo(MonsterGroup group) {
        List<String> valid = ChimeraMonstersController.state.killedMonsters.runData.stream().filter(ghosts::containsKey).collect(Collectors.toList());
        if (valid.isEmpty()) return;

        String chosen = valid.get(AbstractDungeon.monsterRng.random(0, valid.size() - 1));
        AbstractMonster ghost = ghosts.get(chosen).apply(0f, 300f);

        ChimeraMonstersController.applyModifier(ghost, new GhostMod());
        MonsterSpawnHelper.rectifyPositions(ghost, group, true, true, true, false);
    }
}
