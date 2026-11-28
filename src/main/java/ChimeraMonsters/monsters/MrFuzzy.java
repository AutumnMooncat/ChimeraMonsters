package ChimeraMonsters.monsters;

import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.actions.DoAction;
import ChimeraMonsters.orbs.MonsterFrost;
import ChimeraMonsters.orbs.MonsterLightning;
import ChimeraMonsters.powers.OrbMasterPower;
import ChimeraMonsters.util.IntentManager;
import ChimeraMonsters.util.IntentPayload;
import ChimeraMonsters.util.MonsterOrbHelper;
import com.badlogic.gdx.math.MathUtils;
import com.esotericsoftware.spine.AnimationState;
import com.megacrit.cardcrawl.actions.AbstractGameAction;
import com.megacrit.cardcrawl.actions.animations.AnimateShakeAction;
import com.megacrit.cardcrawl.actions.animations.AnimateSlowAttackAction;
import com.megacrit.cardcrawl.actions.animations.VFXAction;
import com.megacrit.cardcrawl.actions.common.*;
import com.megacrit.cardcrawl.actions.utility.SFXAction;
import com.megacrit.cardcrawl.actions.utility.WaitAction;
import com.megacrit.cardcrawl.cards.DamageInfo;
import com.megacrit.cardcrawl.cards.status.Burn;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.orbs.AbstractOrb;
import com.megacrit.cardcrawl.orbs.EmptyOrbSlot;
import com.megacrit.cardcrawl.powers.CurlUpPower;
import com.megacrit.cardcrawl.powers.MinionPower;
import com.megacrit.cardcrawl.powers.WeakPower;
import com.megacrit.cardcrawl.vfx.combat.WebEffect;

import java.util.ArrayList;

public class MrFuzzy extends AbstractEasyMonster {
    public static final String ID = ChimeraMonstersMod.makeID(MrFuzzy.class.getSimpleName());
    private static final byte BITE = 1;
    private static final byte WEAK = 2;
    private boolean isOpen = true;
    private static final String CLOSED_STATE = "CLOSED";
    private static final String OPEN_STATE = "OPEN";
    private static final String REAR_IDLE_STATE = "REAR_IDLE";
    private static final String REAR_STATE = "REAR";

    public MrFuzzy(float offsetX, float offsetY) {
        super(ID, EnemyType.NORMAL, 17, 0.0F, -5.0F, 260.0F, 200.0F, null, offsetX, offsetY); // 180w, 140h
        // Reciprocal scale is used so <1 is bigger
        loadAnimation("images/monsters/theBottom/louseGreen/skeleton.atlas", "images/monsters/theBottom/louseGreen/skeleton.json", 0.7F);
        AnimationState.TrackEntry e = this.state.setAnimation(0, "idle", true);
        e.setTime(e.getEndTime() * MathUtils.random());
        
        setHp(scaleTougher(this, 22, 24), scaleTougher(this, 34, 36));
        DamageInfo biteDmg = new DamageInfo(this, scaleDeadlier(this, 7, 10, 9, 12).intValue());
        linkDamage(BITE, biteDmg);
        addMove(BITE, Intent.ATTACK, biteDmg.base);
        addMove(monStrings.MOVES[0], WEAK, Intent.DEBUFF);
    }

    @Override
    public void usePreBattleAction() {
        int base = scaleTougher(this, 5, 6);
        addToBot(new ApplyPowerAction(this, this, new CurlUpPower(this, scaleAbilities(this, base, base + 6, base + 7, base + 12).intValue())));
        addToBot(new ApplyPowerAction(this, this, new MinionPower(this)));
    }

    @Override
    public void takeTurn() {
        switch (nextMove) {
            case BITE:
                if (!this.isOpen) {
                    addToBot(new ChangeStateAction(this, OPEN_STATE));
                    addToBot(new WaitAction(0.5F));
                }

                addToBot(new AnimateSlowAttackAction(this));
                addToBot(new DamageAction(AbstractDungeon.player, moveDamages.get(nextMove), AbstractGameAction.AttackEffect.BLUNT_LIGHT));
                break;
            case WEAK:
                if (!this.isOpen) {// 94
                    addToBot(new ChangeStateAction(this, REAR_STATE));
                    addToBot(new WaitAction(1.2F));
                } else {
                    addToBot(new ChangeStateAction(this, REAR_IDLE_STATE));
                    addToBot(new WaitAction(0.9F));
                }
                addToBot(new SFXAction("ATTACK_MAGIC_FAST_3", MathUtils.random(0.88F, 0.92F), true));
                addToBot(new VFXAction(new WebEffect(AbstractDungeon.player, hb.cX - 70.0F * Settings.scale, hb.cY + 10.0F * Settings.scale)));
                addToBot(new ApplyPowerAction(AbstractDungeon.player, this, new WeakPower(AbstractDungeon.player, 2, true), 2));
                break;
        }

        addToBot(new RollMoveAction(this));
    }

    @Override
    public void changeState(String stateName) {
        switch (stateName) {
            case CLOSED_STATE:
                state.setAnimation(0, "transitiontoclosed", false);
                state.addAnimation(0, "idle closed", true, 0.0F);
                isOpen = false;
                break;
            case OPEN_STATE:
                state.setAnimation(0, "transitiontoopened", false);
                state.addAnimation(0, "idle", true, 0.0F);
                isOpen = true;
                break;
            case REAR_IDLE_STATE:
                state.setAnimation(0, "rear", false);
                state.addAnimation(0, "idle", true, 0.0F);
                isOpen = true;
                break;
            default:
                state.setAnimation(0, "transitiontoopened", false);
                state.addAnimation(0, "rear", false, 0.0F);
                state.addAnimation(0, "idle", true, 0.0F);
                isOpen = true;
                break;
        }
    }

    @Override
    protected void getMove(int i) {
        ArrayList<Byte> moves = new ArrayList<>();
        boolean harder = scaleAbilities(this, false, true);
        if (!lastTwoMoves(BITE)) {
            moves.add(BITE);
            moves.add(BITE);
            moves.add(BITE);
        }
        if (!lastTwoMoves(WEAK) && !(harder && lastMove(WEAK))) {
            moves.add(WEAK);
        }
        setMoveInfo(choiceFromRoll(i, moves));
    }
}
