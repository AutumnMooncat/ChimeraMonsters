package ChimeraMonsters.modifiers.monsters.special;

import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.modifiers.monsters.AbstractMonsterModifier;
import ChimeraMonsters.powers.LouseLoverPower;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;

public class LouseLoverMod extends AbstractMonsterModifier {
    public static final String ID = ChimeraMonstersMod.makeID(LouseLoverMod.class.getSimpleName());

    public LouseLoverMod() {
        super(ID, ModifierRarity.SPECIAL);
    }

    @Override
    protected boolean validMonster(AbstractMonster monster, MonsterGroup context) {
        return true;
    }

    @Override
    public void applyTo(AbstractMonster monster) {
        applyPowersToCreature(monster, new LouseLoverPower(monster, scaleAbilities(monster, 2, 3)));
    }

    @Override
    public AbstractMonsterModifier makeCopy() {
        return new LouseLoverMod();
    }
}
