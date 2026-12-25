package ChimeraMonsters.util;

import ChimeraMonsters.ChimeraMonstersMod;
import ChimeraMonsters.patches.MonsterFields;
import ChimeraMonsters.patches.MonsterGroupFields;
import basemod.BaseMod;
import basemod.ReflectionHacks;
import com.badlogic.gdx.math.Vector2;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.Hitbox;
import com.megacrit.cardcrawl.helpers.MonsterHelper;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.monsters.MonsterGroup;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.stream.Collectors;

public class MonsterSpawnHelper {
    public static Class<?> unbox(Class<?> clazz) {
        if (Boolean.class.equals(clazz)) return boolean.class;
        if (Byte.class.equals(clazz)) return byte.class;
        if (Character.class.equals(clazz)) return char.class;
        if (Short.class.equals(clazz)) return short.class;
        if (Integer.class.equals(clazz)) return int.class;
        if (Long.class.equals(clazz)) return long.class;
        if (Float.class.equals(clazz)) return float.class;
        if (Double.class.equals(clazz)) return double.class;
        if (Void.class.equals(clazz)) return void.class;
        return clazz;
    }

    public static List<AbstractMonster> getSplitMonsters(AbstractMonster original) {
        return getSplitMonsters(original, MonsterGroupFields.encounterID.get(AbstractDungeon.getCurrRoom().monsters));
    }

    public static List<AbstractMonster> getSplitMonsters(AbstractMonster original, String encounterID) {
        ArrayList<AbstractMonster> splitMonsters = new ArrayList<>();
        Object[] args = MonsterFields.rawCtorArgs.get(original);
        if (args != null) {
            Class<?>[] gotTypes = Arrays.stream(args).map(o -> unbox(o.getClass())).toArray(Class<?>[]::new);
            for (Constructor<?> ctor : original.getClass().getDeclaredConstructors()) {
                Class<?>[] neededTypes = ctor.getParameterTypes();
                if (Arrays.deepEquals(gotTypes, neededTypes)) {
                    try {
                        AbstractMonster clone1 = (AbstractMonster) ctor.newInstance(args);
                        AbstractMonster clone2 = (AbstractMonster) ctor.newInstance(args);
                        clone1.maxHealth = clone1.currentHealth = original.currentHealth;
                        clone1.drawX = original.drawX - 100f * Settings.xScale;
                        clone1.drawY = original.drawY;
                        clone2.maxHealth = clone2.currentHealth = original.currentHealth;
                        clone2.drawX = original.drawX + 100f * Settings.xScale;
                        clone2.drawY = original.drawY;
                        splitMonsters.add(clone1);
                        splitMonsters.add(clone2);
                        return splitMonsters;
                    } catch (InstantiationException | IllegalAccessException | InvocationTargetException ignored) {}
                }
            }
        }

        int tries=0;
        do {
            MonsterGroup group = BaseMod.getMonster(encounterID);
            if(group==null){
                group = MonsterHelper.getEncounter(encounterID);
            }

            tries++;
            for (AbstractMonster monster : group.monsters) {
                if (monster == null) {
                    ChimeraMonstersMod.logger.warn("Got null monster from {} -> {}", original.name, encounterID);
                    continue;
                }
                if (original.getClass().equals(monster.getClass()) && splitMonsters.size() < 2) {
                    monster.maxHealth=original.currentHealth;
                    monster.currentHealth=monster.maxHealth;
                    monster.drawX= (float) (original.drawX+(Math.pow(-1,(splitMonsters.size()%2+1))*100f*Settings.xScale));
                    monster.drawY=original.drawY;
                    splitMonsters.add(monster);
                }
            }
        } while (splitMonsters.size()<2 && tries < 100);
        if(splitMonsters.size()<2){
            ChimeraMonstersMod.logger.warn("Could not find split monsters");
        }
        return splitMonsters;
    }

    public static void rectifyPositions(AbstractMonster toAdd, MonsterGroup group) {
        rectifyPositions(toAdd, group, true, true, false, false);
    }

    public static void rectifyPositions(AbstractMonster toAdd, MonsterGroup group, boolean canMoveLeft, boolean canMoveRight, boolean canMoveUp, boolean canMoveDown) {
        Map<HitboxData, AbstractCreature> map = new HashMap<>();
        List<HitboxData> movables = new ArrayList<>();
        List<HitboxData> statics = new ArrayList<>();
        List<Balancer> balancers = new ArrayList<>();
        int steps = 0;

        // Populate existing monsters
        for (AbstractMonster monster : group.monsters) {
            HitboxData hbd = new HitboxData(monster.hb);
            movables.add(hbd);
            map.put(hbd, monster);
        }

        // Tether existing monster together
        for (HitboxData datum : movables) {
            for (HitboxData other : movables) {
                if (datum == other) continue;
                balancers.add(new Balancer(datum, other, datum.edgeToEdgeDistance(other), true, true));
            }
        }

        // Add new monster, push from every other monster
        HitboxData toAddData = new HitboxData(toAdd.hb, canMoveLeft, canMoveRight, canMoveUp, canMoveDown);
        for (HitboxData datum : movables) {
            balancers.add(new Balancer(toAddData, datum, 50f*Settings.scale, true, false));
        }
        movables.add(new HitboxData(toAdd.hb, canMoveLeft, canMoveRight, canMoveUp, canMoveDown));
        map.put(toAddData, toAdd);

        // Set up static objects to avoid that cant move (player, walls)
        if (CardCrawlGame.isInARun()) {
            statics.add(new HitboxData(AbstractDungeon.player.hb, false, false, false, false));
        }
        statics.add(new HitboxData(new Hitbox(0, Settings.HEIGHT/2f, 2f, Settings.HEIGHT))); // left
        statics.add(new HitboxData(new Hitbox(Settings.WIDTH, Settings.HEIGHT/2f, 2f, Settings.HEIGHT))); // right
        statics.add(new HitboxData(new Hitbox(Settings.WIDTH/2f, Settings.HEIGHT, Settings.WIDTH, 2f))); // up
        statics.add(new HitboxData(new Hitbox(Settings.WIDTH/2f, 0, Settings.WIDTH, 2f))); // down

        for (HitboxData wall : statics) {
            for (HitboxData movable : movables) {
                balancers.add(new Balancer(wall, movable, 75f*Settings.scale, true, false));
            }
        }


        while (steps < 100) {
            steps++;
            for (Balancer balancer : balancers) {
                balancer.calculateForces();
            }
            for (HitboxData datum : movables) {
                Vector2 sum = datum.rectifyForces();
                AbstractCreature thing = map.get(datum);
                if (thing != null) {
                    thing.drawX += sum.x;
                    thing.drawY += sum.y;
                    ReflectionHacks.privateMethod(AbstractCreature.class, "refreshHitboxLocation").invoke(thing);
                }
            }
            for (HitboxData wall : statics) {
                wall.forces.clear();
            }
        }

        int position = 0;
        for (AbstractMonster mo : group.monsters) {
            if (toAdd.drawX > mo.drawX) {
                position++;
            }
        }

        group.addMonster(position, toAdd);
    }

    public static class HitboxData {
        public Hitbox hb;
        public boolean canMoveLeft;
        public boolean canMoveRight;
        public boolean canMoveUp;
        public boolean canMoveDown;
        public boolean wasOOB;
        public List<Vector2> forces = new ArrayList<>();

        public HitboxData(Hitbox hb) {
            this(hb, true, true, false, false);
        }

        public HitboxData(Hitbox hb, boolean left, boolean right, boolean up, boolean down) {
            this.hb = hb;
            this.wasOOB = isOOB();
            if (!wasOOB) {
                this.canMoveLeft = left;
                this.canMoveRight = right;
                this.canMoveUp = up;
                this.canMoveDown = down;
            }
        }

        public boolean isOOB() {
            return hb.cX + hb.width/2f > Settings.WIDTH || hb.cX - hb.width/2f < 0 || hb.cY + hb.height/2f > Settings.HEIGHT || hb.cY - hb.height/2f < 0;
        }

        public Vector2 vectorTo(HitboxData other) {
            return new Vector2(other.hb.cX - hb.cX, other.hb.cY - hb.cY);
        }

        public float edgeToEdgeDistance(HitboxData other) {
            return Math.max(Math.abs(other.hb.cX - hb.cX) - (other.hb.width/2f + hb.width/2f), Math.abs(other.hb.cY - hb.cY) - (other.hb.height/2f + hb.height/2f));
        }

        public Vector2 rectifyForces() {
            Vector2 force = new Vector2();
            for (Vector2 vec : forces) {
                force.add(vec);
            }
            forces.clear();
            return force;
        }
    }

    public static class Balancer {
        public static final float FACTOR = 10f;
        public boolean canPush;
        public boolean canPull;
        public float length;
        public float stiffness;
        public HitboxData pointA;
        public HitboxData pointB;

        public Balancer(HitboxData p1, HitboxData p2) {
            this(p1, p2, p1.edgeToEdgeDistance(p2));
        }

        public Balancer(HitboxData p1, HitboxData p2, float len) {
            this(p1, p2, len, true, true);
        }

        public Balancer(HitboxData p1, HitboxData p2, float len, boolean push, boolean pull) {
            this(p1, p2, len, 1f, push, pull);
        }

        public Balancer(HitboxData p1, HitboxData p2, float len, float stiff, boolean push, boolean pull) {
            pointA = p1;
            pointB = p2;
            length = len;
            stiffness = stiff;
            canPush = push;
            canPull = pull;
        }

        public void calculateForces() {
            float absDist = pointA.edgeToEdgeDistance(pointB);
            float delta = absDist - length;
            if (delta == 0 || (delta > 0 && !canPull) || (delta < 0 && !canPush)) return;
            Vector2 vecAB = pointA.vectorTo(pointB).nor().scl(delta/2 * stiffness/FACTOR);
            Vector2 vecBA = pointB.vectorTo(pointA).nor().scl(delta/2 * stiffness/FACTOR);
            if ((vecAB.x > 0 && !pointA.canMoveRight) || (vecAB.x < 0 && !pointA.canMoveLeft)) {
                vecAB.x = 0;
                vecBA.x *= 2;
            }
            if ((vecAB.y > 0 && !pointA.canMoveUp) || (vecAB.y < 0 && !pointA.canMoveDown)) {
                vecAB.y = 0;
                vecBA.y *= 2;
            }
            if ((vecBA.x > 0 && !pointB.canMoveRight) || (vecBA.x < 0 && !pointB.canMoveLeft)) {
                vecBA.x = 0;
                vecAB.x *= 2;
            }
            if ((vecBA.y > 0 && !pointB.canMoveUp) || (vecBA.y < 0 && !pointB.canMoveDown)) {
                vecBA.y = 0;
                vecAB.y *= 2;
            }
            pointA.forces.add(vecAB);
            pointB.forces.add(vecBA);
        }
    }
}
