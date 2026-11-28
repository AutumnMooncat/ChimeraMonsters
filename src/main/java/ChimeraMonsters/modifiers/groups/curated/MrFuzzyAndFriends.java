package ChimeraMonsters.modifiers.groups.curated;

import ChimeraMonsters.ChimeraMonstersController;
import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.modifiers.monsters.special.LouseLoverMod;
import ChimeraMonsters.monsters.MrFuzzy;
import ChimeraMonsters.monsters.OrbMaster;
import ChimeraMonsters.patches.MonsterFields;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;
import com.megacrit.cardcrawl.monsters.city.Centurion;
import com.megacrit.cardcrawl.monsters.city.Healer;

public class MrFuzzyAndFriends extends AbstractCuratedModifier {
    public static final String ID = ChimeraMonstersMod.makeID(MrFuzzyAndFriends.class.getSimpleName());

    public MrFuzzyAndFriends() {
        super(ID);
    }

    @Override
    public ModifierRarity getModRarity() {
        return ModifierRarity.COMMON;
    }

    @Override
    protected boolean validGroup(MonsterGroup group) {
        return group.monsters.size() == 2 && group.monsters.get(0) instanceof Centurion && group.monsters.get(1) instanceof Healer;
    }

    @Override
    public void applyTo(MonsterGroup group) {
        AbstractMonster cent = group.monsters.get(0);
        AbstractMonster myst = group.monsters.get(1);
        float x = MonsterFields.rawOffsetX.get(cent) - 300f;
        float y = MonsterFields.rawOffsetY.get(cent);
        cent.drawX += 50f * Settings.xScale;
        myst.drawX += 50f * Settings.xScale;
        group.monsters.add(0, new MrFuzzy(x, y));
        ChimeraMonstersController.applyModifier(cent, new LouseLoverMod());
    }
}
