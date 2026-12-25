package ChimeraMonsters.powers;

import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.powers.interfaces.CountsAsDeadPower;
import ChimeraMonsters.powers.interfaces.MonsterCantDiePower;
import ChimeraMonsters.powers.interfaces.OnOtherMonsterKilledPower;
import ChimeraMonsters.powers.interfaces.RenderModifierPower;
import ChimeraMonsters.util.ShaderCompiler;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.evacipated.cardcrawl.mod.stslib.patches.NeutralPowertypePatch;
import com.megacrit.cardcrawl.actions.animations.AnimateShakeAction;
import com.megacrit.cardcrawl.actions.common.SuicideAction;
import com.megacrit.cardcrawl.actions.utility.HideHealthBarAction;
import com.megacrit.cardcrawl.cards.DamageInfo;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.localization.PowerStrings;
import com.megacrit.cardcrawl.monsters.AbstractMonster;

public class GhostPower extends AbstractEasyPower implements RenderModifierPower, MonsterCantDiePower, CountsAsDeadPower, OnOtherMonsterKilledPower {
    public static final String POWER_ID = ChimeraMonstersMod.makeID(GhostPower.class.getSimpleName());
    private static final ShaderProgram sp = ShaderCompiler.make("shaders/grayscale/vertexShader.vs", "shaders/grayscale/fragShader.fs");
    private static final PowerStrings powerStrings = CardCrawlGame.languagePack.getPowerStrings(POWER_ID);
    public static final String NAME = powerStrings.NAME;
    public static final String[] DESCRIPTIONS = powerStrings.DESCRIPTIONS;
    private boolean lifeLock = true;

    public GhostPower(AbstractCreature owner) {
        super(POWER_ID, NAME, NeutralPowertypePatch.NEUTRAL, false, owner, -1);
        this.loadRegion("phantasmal");
        priority = -99;
    }

    @Override
    public void onInitialApplication() {
        owner.currentHealth = owner.maxHealth = 999;
        owner.healthBarUpdatedEvent();
    }

    @Override
    public void updateDescription() {
        this.description = DESCRIPTIONS[0];
    }

    @Override
    public void onRender(SpriteBatch sb, TextureRegion tex) {
        Color origColor = sb.getColor();
        sb.setColor(new Color(1f, 1f, 1f, 0.25f));
        render(sb, tex, 0, 25f, 1, 1, 15);
        blitShader(sb, tex, sp);
        sb.setColor(origColor);
    }

    @Override
    public float animationRate() {
        return 0.9f;
    }

    @Override
    public boolean cantDie(AbstractMonster monsterOwner) {
        return lifeLock;
    }

    @Override
    public void onPreventDeath(AbstractMonster monsterOwner) {}

    @Override
    public int onAttacked(DamageInfo info, int damageAmount) {
        flash();
        owner.currentHealth = owner.maxHealth + damageAmount;
        return damageAmount;
    }

    @Override
    public void onMonsterKilled(AbstractMonster killed) {
        lifeLock = false;
        if (AbstractDungeon.getMonsters().areMonstersBasicallyDead() && owner instanceof AbstractMonster) {
            addToBot(new AnimateShakeAction(owner, 1f, 0.1f));
            addToBot(new HideHealthBarAction(owner));
            addToBot(new SuicideAction((AbstractMonster) owner, false));
            //((AbstractMonster) owner).escape();
        } else {
            lifeLock = true;
        }
    }

    @Override
    public boolean alwaysFullHp() {
        return true;
    }

    @Override
    public boolean renderAsDead() {
        return true;
    }

    @Override
    public boolean groupBasicallyDeadCheck() {
        return true;
    }

    @Override
    public boolean groupDeadCheck() {
        return false;
    }

    @Override
    public boolean selfDeadOrEscapedCheck() {
        return false;
    }
}
