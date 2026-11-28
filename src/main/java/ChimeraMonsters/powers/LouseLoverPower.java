package ChimeraMonsters.powers;

import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.monsters.MrFuzzy;
import ChimeraMonsters.patches.EnemyMoveInfoFields;
import ChimeraMonsters.powers.interfaces.IntentInterceptingPower;
import ChimeraMonsters.powers.interfaces.OnOtherMonsterKilledPower;
import com.megacrit.cardcrawl.actions.animations.AnimateHopAction;
import com.megacrit.cardcrawl.actions.animations.TalkAction;
import com.megacrit.cardcrawl.actions.common.ApplyPowerAction;
import com.megacrit.cardcrawl.actions.common.HealAction;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.localization.PowerStrings;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.EnemyMoveInfo;
import com.megacrit.cardcrawl.monsters.exordium.LouseDefensive;
import com.megacrit.cardcrawl.monsters.exordium.LouseNormal;
import com.megacrit.cardcrawl.powers.StrengthPower;

public class LouseLoverPower extends AbstractInternalLogicPower implements IntentInterceptingPower, OnOtherMonsterKilledPower {
    public static final String POWER_ID = ChimeraMonstersMod.makeID(LouseLoverPower.class.getSimpleName());
    private static final PowerStrings powerStrings = CardCrawlGame.languagePack.getPowerStrings(POWER_ID);
    public int cooldown = 1;

    public LouseLoverPower(AbstractCreature owner, int amount) {
        super(POWER_ID, owner, amount);
    }

    @Override
    public void otherIntentPicked(EnemyMoveInfo nextMove) {
        if (cooldown > 0) {
            cooldown--;
        }
    }

    @Override
    public float interceptRate(EnemyMoveInfo intendedMove) {
        if (AbstractDungeon.getMonsters().monsters.stream().anyMatch(m -> !m.isDeadOrEscaped() && isLouse(m))) {
            return cooldown == 0 ? 0.4f : 0f;
        }
        return 0f;
    }

    @Override
    public void setInterceptIntent(EnemyMoveInfo replacedMove) {
        EnemyMoveInfo info = new EnemyMoveInfo((byte) -1, AbstractMonster.Intent.BUFF, -1, 0, false);
        EnemyMoveInfoFields.name.set(info, powerStrings.DESCRIPTIONS[0]);
        overrideMove(owner, info);
    }

    @Override
    public boolean performIntercept() {
        cooldown = 2;
        addToBot(new AnimateHopAction(owner));
        addToBot(new TalkAction(owner, powerStrings.DESCRIPTIONS[AbstractDungeon.miscRng.random(1, 3)]));
        for (AbstractMonster monster : AbstractDungeon.getMonsters().monsters) {
            if (!monster.isDeadOrEscaped() && isLouse(monster)) {
                addToBot(new ApplyPowerAction(monster, owner, new StrengthPower(monster, amount)));
            }
        }
        return restoreReplacedMove(owner);
    }

    @Override
    public boolean setFollowupInterceptionIntent() {
        return false;
    }

    private boolean isLouse(AbstractMonster m) {
        return m instanceof MrFuzzy || m instanceof LouseNormal || m instanceof LouseDefensive;
    }

    @Override
    public void onMonsterKilled(AbstractMonster killed) {
        if (isLouse(killed)) {
            addToBot(new TalkAction(owner, powerStrings.DESCRIPTIONS[4]));
            if (isActive(owner)) {
                removeAndResetInterceptor(owner);
            }
        }
    }
}
