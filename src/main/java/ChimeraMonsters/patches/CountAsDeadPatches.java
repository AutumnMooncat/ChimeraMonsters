package ChimeraMonsters.patches;

import ChimeraMonsters.powers.interfaces.CountsAsDeadPower;
import com.badlogic.gdx.graphics.Color;
import com.evacipated.cardcrawl.modthespire.lib.*;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;
import javassist.CannotCompileException;
import javassist.expr.ExprEditor;
import javassist.expr.FieldAccess;
import javassist.expr.MethodCall;

public class CountAsDeadPatches {
    public static boolean shouldRenderAsDead(AbstractCreature __instance) {
        return __instance.powers.stream().anyMatch(p -> p instanceof CountsAsDeadPower && ((CountsAsDeadPower) p).renderAsDead());
    }

    public static boolean shouldCountAsDeadOrEscapedForSelf(AbstractCreature __instance) {
        return __instance.powers.stream().anyMatch(p -> p instanceof CountsAsDeadPower && ((CountsAsDeadPower) p).selfDeadOrEscapedCheck());
    }

    public static boolean shouldAlwaysHaveFullHp(AbstractCreature __instance) {
        return __instance.powers.stream().anyMatch(p -> p instanceof CountsAsDeadPower && ((CountsAsDeadPower) p).alwaysFullHp());
    }

    public static boolean shouldCountAsDeadForGroup(AbstractCreature __instance) {
        return __instance.powers.stream().anyMatch(p -> p instanceof CountsAsDeadPower && ((CountsAsDeadPower) p).groupDeadCheck());
    }

    public static boolean shouldCountAsBasicallyDeadForGroup(AbstractCreature __instance) {
        return __instance.powers.stream().anyMatch(p -> p instanceof CountsAsDeadPower && ((CountsAsDeadPower) p).groupBasicallyDeadCheck());
    }

    @SpirePatch2(clz = MonsterGroup.class, method = "areMonstersDead")
    public static class PretendGroupSeesUsDead {
        @SpireInstrumentPatch
        public static ExprEditor plz() {
            return new ExprEditor() {
                @Override
                public void edit(FieldAccess f) throws CannotCompileException {
                    if (f.getClassName().equals(AbstractMonster.class.getName()) && f.getFieldName().equals("isDead")) {
                        f.replace(String.format("$_ = $proceed($$) || %s.shouldCountAsDeadForGroup(m);", CountAsDeadPatches.class.getName()));
                    }
                }
            };
        }
    }

    @SpirePatch2(clz = MonsterGroup.class, method = "areMonstersBasicallyDead")
    public static class PretendGroupSeesUsBasicallyDead {
        @SpireInstrumentPatch
        public static ExprEditor plz() {
            return new ExprEditor() {
                @Override
                public void edit(FieldAccess f) throws CannotCompileException {
                    if (f.getClassName().equals(AbstractMonster.class.getName()) && f.getFieldName().equals("isDying")) {
                        f.replace(String.format("$_ = $proceed($$) || %s.shouldCountAsBasicallyDeadForGroup(m);", CountAsDeadPatches.class.getName()));
                    }
                }
            };
        }
    }

    @SpirePatch2(clz = AbstractCreature.class, method = "isDeadOrEscaped")
    public static class PretendWeAreDead {
        @SpirePostfixPatch
        public static boolean plz(boolean __result, AbstractCreature __instance) {
            if (shouldCountAsDeadOrEscapedForSelf(__instance)) {
                return true;
            }
            return __result;
        }
    }

    @SpirePatch2(clz = AbstractCreature.class, method = "updateHbAlpha")
    public static class PleaseBeVisible {
        @SpirePostfixPatch
        public static void plz(AbstractCreature __instance, float ___targetHealthBarWidth, Color ___hbShadowColor, Color ___hbBgColor, Color ___hbTextColor, Color ___blockOutlineColor) {
            if (___targetHealthBarWidth == 0f && shouldRenderAsDead(__instance)) {
                ___hbShadowColor.a = __instance.hbAlpha * 0.2f;
                ___hbBgColor.a = __instance.hbAlpha * 0.5f;
                ___hbTextColor.a = __instance.hbAlpha;
                ___blockOutlineColor.a = __instance.hbAlpha;
            }
        }
    }

    @SpirePatch2(clz = AbstractCreature.class, method = "healthBarUpdatedEvent")
    public static class PleaseDontBeVisible {
        @SpirePostfixPatch
        public static void plz(AbstractCreature __instance, @ByRef float[] ___targetHealthBarWidth) {
            if (shouldRenderAsDead(__instance)) {
                ___targetHealthBarWidth[0] = 0f;
            }
        }
    }

    @SpirePatch2(clz = AbstractCreature.class, method = "renderHealthText")
    public static class PleaseRenderInTheCorrectSpot {
        private static float targetWidth;

        // Safety if something else changes the target width to not be 0
        @SpirePrefixPatch
        public static void set(AbstractCreature __instance, @ByRef float[] ___targetHealthBarWidth) {
            targetWidth = ___targetHealthBarWidth[0];
            if (shouldRenderAsDead(__instance)) {
                ___targetHealthBarWidth[0] = 0f;
            }
        }

        @SpirePostfixPatch
        public static void reset(@ByRef float[] ___targetHealthBarWidth) {
            ___targetHealthBarWidth[0] = targetWidth;
        }

        @SpireInstrumentPatch
        public static ExprEditor plz() {
            return new ExprEditor() {
                @Override
                public void edit(MethodCall m) throws CannotCompileException {
                    if (m.getClassName().equals(FontHelper.class.getName()) && m.getMethodName().equals("renderFontCentered")) {
                        m.replace(String.format("$5 = %s.fixOffset(this, $5); $proceed($$);", PleaseRenderInTheCorrectSpot.class.getName()));
                    }
                }
            };
        }

        public static float fixOffset(AbstractCreature __instance, float y) {
            if (shouldRenderAsDead(__instance)) {
                return y + 6f * Settings.scale;
            }
            return y;
        }
    }

    @SpirePatch2(clz = AbstractMonster.class, method = "damage")
    public static class OverkillButNeverKill {
        @SpirePostfixPatch
        public static void noKill(AbstractMonster __instance) {
            if (shouldAlwaysHaveFullHp(__instance)) {
                __instance.currentHealth = __instance.maxHealth;
            }
        }

        /*@SpireInsertPatch(locator = Locator.class, localvars = {"damageAmount"})
        public static void overkill(AbstractMonster __instance, int damageAmount) {
            if (shouldAlwaysHaveFullHp(__instance)) {
                __instance.currentHealth = __instance.maxHealth + damageAmount;
            }
        }*/

        /*public static class Locator extends SpireInsertLocator {
            @Override
            public int[] Locate(CtBehavior ctBehavior) throws Exception {
                Matcher matcher = new Matcher.MethodCallMatcher(Math.class, "min");
                return LineFinder.findInOrder(ctBehavior, matcher);
            }
        }*/
    }
}
