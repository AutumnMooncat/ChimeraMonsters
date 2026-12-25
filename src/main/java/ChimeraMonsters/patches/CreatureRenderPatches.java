package ChimeraMonsters.patches;

import ChimeraMonsters.ChimeraMonstersConfig;
import ChimeraMonsters.monsters.You;
import ChimeraMonsters.powers.interfaces.OnIntentRenderPower;
import ChimeraMonsters.powers.interfaces.RenderModifierPower;
import ChimeraMonsters.ui.HoveringCardManager;
import ChimeraMonsters.util.ImageHelper;
import ChimeraMonsters.util.Wiz;
import ChimeraMonsters.util.matchers.SuperFieldAccessMatcher;
import ChimeraMonsters.util.matchers.SuperMethodCallMatcher;
import basemod.ReflectionHacks;
import basemod.abstracts.CustomMonster;
import com.badlogic.gdx.backends.lwjgl.LwjglGraphics;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Interpolation;
import com.esotericsoftware.spine.Skeleton;
import com.evacipated.cardcrawl.modthespire.lib.*;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.Hitbox;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.orbs.AbstractOrb;
import com.megacrit.cardcrawl.powers.AbstractPower;
import com.megacrit.cardcrawl.stances.AbstractStance;
import javassist.CannotCompileException;
import javassist.CtBehavior;
import javassist.expr.ExprEditor;
import javassist.expr.FieldAccess;
import javassist.expr.MethodCall;

import java.util.ArrayList;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public class CreatureRenderPatches {
    private static final FrameBuffer frontBuffer = ImageHelper.createBuffer();
    private static final FrameBuffer backBuffer = ImageHelper.createBuffer();
    private static final FrameBuffer shaderBuffer = ImageHelper.createBuffer();
    private static final WeakHashMap<AbstractCreature, FrameBuffer> referenceBuffers = new WeakHashMap<>();
    private static final WeakHashMap<AbstractCreature, float[]> referenceTransforms = new WeakHashMap<>();
    private static FrameBuffer activeBuffer = frontBuffer;
    private static boolean capturing = false;
    private static float timeFlux = 1f;
    private static final float[] transform = new float[5];

    public static float[] currentTransform() {
        return transform.clone();
    }

    public static TextureRegion referenceTex(AbstractCreature requested) {
        FrameBuffer refBuffer = referenceBuffers.get(requested);
        if (refBuffer == null) {
            return null;
        }
        return ImageHelper.getBufferTexture(refBuffer);
    }

    public static float[] referenceTransform(AbstractCreature requested) {
        return referenceTransforms.get(requested);
    }

    // TODO - Corrupts state if we have to render manip in the middle of another render manip (such as Mimic)
    private static void beginCapture(AbstractCreature __instance, SpriteBatch sb) {
        capturing = false;
        if (shouldCapture(__instance)) {
            capturing = true;
            prepareTransform(__instance);
            startBuffer(sb);
        }
    }

    private static void endCapture(AbstractCreature __instance, SpriteBatch sb) {
        if (capturing) {
            endBuffer(sb);
            sb.end();
            performModifications(__instance);
            TextureRegion tex = ImageHelper.getBufferTexture(activeBuffer);
            storeReference(__instance, tex);
            sb.begin();
            draw(sb, tex);
            undoTransform(__instance);
            capturing = false;
        }
    }

    // TODO - Allow modification from other sources like vfx or other creatures?
    private static void performModifications(AbstractCreature __instance) {
        for (AbstractPower power : __instance.powers) {
            if (power instanceof RenderModifierPower) {
                blit((RenderModifierPower) power);
            }
        }
    }

    // TODO - Proper handling with interface
    private static boolean shouldCapture(AbstractCreature __instance) {
        if (__instance instanceof AbstractMonster) {
            if (__instance.isDead || ((AbstractMonster) __instance).escaped) {
                return false;
            }
        }
        if (__instance.powers.stream().anyMatch(p -> p instanceof RenderModifierPower)) {
            return true;
        }
        if (__instance == AbstractDungeon.player && Wiz.isInCombat() && AbstractDungeon.getCurrRoom().monsters.monsters.stream().anyMatch(mon -> mon instanceof You)) {
            return true;
        }
        return false;
    }

    private static void storeReference(AbstractCreature __instance, TextureRegion tex) {
        if (!referenceBuffers.containsKey(__instance)) {
            referenceBuffers.put(__instance, ImageHelper.createBuffer());
        }
        referenceTransforms.put(__instance, currentTransform());
        FrameBuffer reference = referenceBuffers.get(__instance);
        SpriteBatch temp = new SpriteBatch();
        ImageHelper.beginBuffer(reference);
        temp.begin();
        temp.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        temp.draw(tex, 0, 0);
        temp.end();
        temp.dispose();
        reference.end();
    }

    private static void blit(RenderModifierPower renderer) {
        TextureRegion tex = ImageHelper.getBufferTexture(activeBuffer);
        swapBuffers();
        SpriteBatch temp = new SpriteBatch();
        ImageHelper.beginBuffer(activeBuffer);
        temp.begin();
        //temp.setBlendFunction(GL20.GL_ONE, GL20.GL_ZERO);
        temp.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        renderer.onRender(temp, tex);
        temp.end();
        temp.dispose();
        activeBuffer.end();
    }

    public static TextureRegion blitShader(SpriteBatch sb, ShaderProgram sp) {
        return blitShader(sb, sp, u -> {});
    }

    public static TextureRegion blitShader(SpriteBatch sb, ShaderProgram sp, Consumer<ShaderProgram> uniforms) {
        sb.end();
        activeBuffer.end();
        TextureRegion tex = ImageHelper.getBufferTexture(activeBuffer);
        SpriteBatch temp = new SpriteBatch();
        ImageHelper.beginBuffer(shaderBuffer);
        temp.begin();
        temp.setShader(sp);
        uniforms.accept(sp);
        //temp.setBlendFunction(GL20.GL_ONE, GL20.GL_ZERO);
        temp.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        temp.draw(tex, 0, 0);
        temp.end();
        temp.dispose();
        shaderBuffer.end();
        TextureRegion ret = ImageHelper.getBufferTexture(shaderBuffer);
        ImageHelper.beginBuffer(activeBuffer);
        sb.begin();
        return ret;
    }

    private static void swapBuffers() {
        if (activeBuffer == frontBuffer) {
            activeBuffer = backBuffer;
        } else {
            activeBuffer = frontBuffer;
        }
    }

    private static void startBuffer(SpriteBatch sb) {
        sb.end();
        ImageHelper.beginBuffer(activeBuffer);
        sb.begin();
    }

    private static void endBuffer(SpriteBatch sb) {
        sb.end();
        activeBuffer.end();
        sb.begin();
    }

    private static void draw(SpriteBatch sb, TextureRegion r) {
        Color origColor = sb.getColor();
        int src = sb.getBlendSrcFunc();
        int dst = sb.getBlendDstFunc();
        sb.setColor(Color.WHITE);
        //sb.setBlendFunction(GL20.GL_ONE, GL20.GL_ZERO);
        sb.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        sb.draw(r, transform[0] + transform[2] - Settings.WIDTH/2f, transform[1] + transform[3] + transform[4] - Settings.HEIGHT/2f);
        sb.setColor(origColor);
        sb.setBlendFunction(src, dst);
    }

    private static void prepareTransform(AbstractCreature __instance) {
        transform[0] = __instance.drawX;
        transform[1] = __instance.drawY;
        transform[2] = __instance.animX;
        transform[3] = __instance.animY;
        __instance.drawX = Settings.WIDTH/2f;
        __instance.drawY = Settings.HEIGHT/2f;
        __instance.animX = 0;
        __instance.animY = 0;
        Skeleton skel = ReflectionHacks.getPrivate(__instance, AbstractCreature.class, "skeleton");
        Texture img = null;
        if (__instance instanceof AbstractMonster) {
            img = ReflectionHacks.getPrivate(__instance, AbstractMonster.class, "img");
        }
        if (skel == null) {
            if (img != null) {
                __instance.drawY -= img.getHeight() * Settings.scale / 2f;
                transform[4] = img.getHeight() * Settings.scale / 2f;
            }
        } else {
            __instance.drawY -= skel.getData().getHeight() / 2f;
            transform[4] = skel.getData().getHeight() / 2f;
        }
    }

    private static void undoTransform(AbstractCreature __instance) {
        __instance.drawX = transform[0];
        __instance.drawY = transform[1];
        __instance.animX = transform[2];
        __instance.animY = transform[3];
        transform[0] = 0;
        transform[1] = 0;
        transform[2] = 0;
        transform[3] = 0;
        transform[4] = 0;
    }

    public static void render(SpriteBatch sb, TextureRegion tex) {
        render(sb, tex, 0, 0, 1, 1, 0);
    }

    public static void render(SpriteBatch sb, TextureRegion tex, float offsetX, float offsetY) {
        render(sb, tex, offsetX, offsetY, 1, 1, 0);
    }

    public static void render(SpriteBatch sb, TextureRegion tex, float scale) {
        render(sb, tex, 0, 0, scale, scale, 0);
    }

    public static void render(SpriteBatch sb, TextureRegion tex, float offsetX, float offsetY, float scale, float angle) {
        render(sb, tex, offsetX, offsetY, scale, scale, angle);
    }

    public static void render(SpriteBatch sb, TextureRegion tex, float offsetX, float offsetY, float scaleX, float scaleY, float angle) {
        int w = tex.getRegionWidth();
        int h = tex.getRegionHeight();
        int w2 = (int) (w/2f);
        int h2 = (int) (h/2f);
        //sb.draw(tex, offsetX, offsetY, w2, h2, w, h, scaleX, scaleY, angle);
        sb.draw(tex, Settings.WIDTH/2f - w2 + offsetX * Settings.scale, Settings.HEIGHT/2f - h2 + offsetY * Settings.scale, w2, h2, w, h, scaleX, scaleY, angle);
    }

    public static void render(SpriteBatch sb, Texture tex, float offsetX, float offsetY, float scaleX, float scaleY, float angle) {
        int w = tex.getWidth();
        int h = tex.getHeight();
        int w2 = (int) (w/2f);
        int h2 = (int) (h/2f);
        //sb.draw(tex, offsetX, offsetY, w2, h2, w, h, scaleX, scaleY, angle);
        sb.draw(tex, Settings.WIDTH/2f - w2 + offsetX * Settings.scale, Settings.HEIGHT/2f - h2 + offsetY * Settings.scale, w2, h2, w, h, scaleX, scaleY, angle, 0, 0, w, h, false, false);
    }

    public static void renderRescale(SpriteBatch sb, TextureRegion tex, float offsetX, float offsetY, float scaleX, float scaleY, float angle) {
        int w = tex.getRegionWidth();
        int h = tex.getRegionHeight();
        int w2 = (int) (w/2f);
        int h2 = (int) (h/2f);
        sb.draw(tex, Settings.WIDTH/2f - w2 + offsetX * Settings.scale, Settings.HEIGHT/2f - h2 + offsetY * Settings.scale, w2, h2, w, h, scaleX * Settings.scale, scaleY * Settings.scale, angle);
    }

    @SpirePatch2(clz = AbstractMonster.class, method = "render")
    @SpirePatch2(clz = CustomMonster.class, method = "render")
    public static class RenderTime {
        public static boolean didIntents;

        @SpirePrefixPatch
        public static void onAtStart(AbstractMonster __instance, SpriteBatch sb) {
            timeFlux = 1f;
            for (AbstractPower power : __instance.powers) {
                if (power instanceof RenderModifierPower) {
                    timeFlux *= ((RenderModifierPower) power).animationRate();
                }
            }
            Color orig = sb.getColor();
            sb.setColor(Color.WHITE);
            AbstractStance stance = MonsterFields.stance.get(__instance);
            if (stance != null) {
                stance.render(sb);
            }
            ArrayList<AbstractOrb> orbs = MonsterFields.orbs.get(__instance);
            if (orbs != null) {
                for (AbstractOrb orb : orbs) {
                    orb.render(sb);
                }
            }
            sb.setColor(orig);
            beginCapture(__instance, sb);
        }

        @SpireInsertPatch(locator = Locator.class)
        public static void offBeforeIntents(AbstractMonster __instance, SpriteBatch sb) {
            endCapture(__instance, sb);
        }

        @SpireInsertPatch(locator = LocatorTwoElectricBoogaloo.class)
        public static void intentsStart(AbstractMonster __instance, SpriteBatch sb) {
            didIntents = true;
            for (AbstractPower power : __instance.powers) {
                if (power instanceof OnIntentRenderPower) {
                    ((OnIntentRenderPower) power).preIntentRender(sb);
                }
            }
        }

        @SpireInsertPatch(locator = LocatorThreeElectricBeegalee.class)
        public static void intentsDone(AbstractMonster __instance, SpriteBatch sb) {
            if (!didIntents) return;
            didIntents = false;
            for (AbstractPower power : __instance.powers) {
                if (power instanceof OnIntentRenderPower) {
                    ((OnIntentRenderPower) power).postIntentRender(sb);
                }
            }
        }

        @SpirePostfixPatch
        public static void renderCards(AbstractMonster __instance, SpriteBatch sb) {
            // Safety if buffer was left on
            endCapture(__instance, sb);

            Color orig = sb.getColor();
            sb.setColor(Color.WHITE);
            HoveringCardManager manager = MonsterFields.cardManager.get(__instance);
            if (manager != null) {
                manager.render(sb);
            }
            sb.setColor(orig);
            timeFlux = 1f;
        }

        public static class Locator extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                Matcher m = new SuperFieldAccessMatcher(AbstractCreature.class, "isDying");
                return LineFinder.findInOrder(ctBehavior, m);
            }
        }

        public static class LocatorTwoElectricBoogaloo extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                Matcher m = new SuperMethodCallMatcher(AbstractMonster.class, "renderIntentVfxBehind");
                return LineFinder.findInOrder(ctBehavior, m);
            }
        }

        public static class LocatorThreeElectricBeegalee extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                Matcher m = new Matcher.MethodCallMatcher(Hitbox.class, "render");
                return LineFinder.findInOrder(ctBehavior, m);
            }
        }
    }

    @SpirePatch2(clz = AbstractPlayer.class, method = "render")
    public static class RenderTimePlayer {
        @SpireInsertPatch(locator = OnLocator.class)
        public static void onBeforeImage(AbstractPlayer __instance, SpriteBatch sb) {
            beginCapture(__instance, sb);
        }

        @SpireInsertPatch(locator = OffLocator.class)
        public static void offBeforeHitbox(AbstractPlayer __instance, SpriteBatch sb) {
            endCapture(__instance, sb);
        }

        public static class OnLocator extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                Matcher m = new Matcher.FieldAccessMatcher(AbstractPlayer.class, "renderCorpse");
                return LineFinder.findInOrder(ctBehavior, m);
            }
        }

        public static class OffLocator extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                Matcher m = new Matcher.MethodCallMatcher(Hitbox.class, "render");
                return LineFinder.findInOrder(ctBehavior, m);
            }
        }
    }

    @SpirePatch(clz = LwjglGraphics.class, method = "getDeltaTime")
    public static class TimeIsRelative {
        @SpirePostfixPatch
        public static float speedAdjustment(float result, LwjglGraphics self) {
            return result * timeFlux;
        }
    }

    @SpirePatch2(clz = AbstractMonster.class, method = "renderName")
    public static class NameStuff {
        @SpireInstrumentPatch
        public static ExprEditor plz() {
            return new ExprEditor() {
                @Override
                public void edit(FieldAccess f) throws CannotCompileException {
                    if (f.isReader() && f.getClassName().equals(AbstractPlayer.class.getName()) && f.getFieldName().equals("isDraggingCard")) {
                        f.replace(String.format("if (%s.alwaysShowName()) { this.hoverTimer = 1f; $_ = false; } else { $_ = $proceed($$); }", ChimeraMonstersConfig.class.getName()));
                    }
                }
            };
        }

        public static float nameOffset() {
            // Undo 8px offset + Undo 16px healthHb offset + Add shift
            return (8f + 16f + 28f) * Settings.scale;
        }

        @SpireInsertPatch(locator = Locator.class, localvars = {"y", "x"})
        public static void plz2(AbstractMonster __instance, SpriteBatch sb, @ByRef float[] y, @ByRef float[] x) {
            if (ChimeraMonstersConfig.alwaysShowName()) {
                // Undo 8px offset + Undo 16px healthHb offset + Add shift
                y[0] += nameOffset();
                x[0] = __instance.healthHb.cX;
            }
        }

        public static class Locator extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                return LineFinder.findInOrder(ctBehavior, new Matcher.MethodCallMatcher(SpriteBatch.class, "setColor"));
            }
        }
    }

    @SpirePatch2(clz = AbstractCreature.class, method = "renderHealth")
    public static class HealthBarStuff {
        @SpireInsertPatch(locator = Locator.class, localvars = {"y"})
        public static void plz(AbstractCreature __instance, SpriteBatch sb, @ByRef float[] y) {
            if (__instance instanceof AbstractMonster && ChimeraMonstersConfig.alwaysShowName()) {
                y[0] -= 16f * Settings.scale;
            }
        }

        public static class Locator extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                return LineFinder.findInOrder(ctBehavior, new Matcher.MethodCallMatcher(AbstractCreature.class, "renderHealthBg"));
            }
        }
    }

    @SpirePatch2(clz = AbstractCreature.class, method = "refreshHitboxLocation")
    public static class MoreHealthBarStuff {
        @SpirePostfixPatch
        public static void plz(AbstractCreature __instance) {
            if (__instance instanceof AbstractMonster && ChimeraMonstersConfig.alwaysShowName()) {
                __instance.healthHb.moveY(__instance.healthHb.cY - 16f * Settings.scale);
            }
        }
    }
}
