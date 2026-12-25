package ChimeraMonsters.powers.interfaces;

public interface CountsAsDeadPower {
    boolean alwaysFullHp();
    boolean renderAsDead();
    boolean groupBasicallyDeadCheck();
    boolean groupDeadCheck();
    boolean selfDeadOrEscapedCheck();
}
