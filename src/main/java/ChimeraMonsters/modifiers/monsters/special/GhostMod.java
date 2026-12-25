package ChimeraMonsters.modifiers.monsters.special;

import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.modifiers.monsters.AbstractMonsterModifier;
import ChimeraMonsters.powers.GhostPower;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;
import com.megacrit.cardcrawl.powers.MinionPower;

public class GhostMod extends AbstractMonsterModifier {
    public static final String ID = ChimeraMonstersMod.makeID(GhostMod.class.getSimpleName());

    public GhostMod() {
        super(ID, ModifierRarity.SPECIAL);
    }

    @Override
    protected boolean validMonster(AbstractMonster monster, MonsterGroup context) {
        return true;
    }

    @Override
    public void applyTo(AbstractMonster monster) {
        applyPowersToCreature(monster, new GhostPower(monster));
        //applyPowersToCreature(monster, new MinionPower(monster));
    }

    @Override
    public AbstractMonsterModifier makeCopy() {
        return new GhostMod();
    }
}
