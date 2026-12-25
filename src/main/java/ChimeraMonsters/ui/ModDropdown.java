package ChimeraMonsters.ui;

import basemod.IUIElement;
import basemod.ModPanel;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.screens.options.DropdownMenu;
import com.megacrit.cardcrawl.screens.options.DropdownMenuListener;

import java.util.function.Consumer;

public class ModDropdown implements IUIElement, DropdownMenuListener {
    private static ModDropdown active;
    private static int layers;
    private final int layer;
    public Consumer<Integer> selectionFunc;
    public DropdownMenu menu;
    public ModPanel parent;
    public float x;
    public float y;

    public ModDropdown(float xPos, float yPos, String[] options, int chosenIndex, ModPanel p, Consumer<Integer> func) {
        this.selectionFunc = func;
        this.menu = new DropdownMenu(this, options, FontHelper.tipBodyFont, Settings.CREAM_COLOR);
        this.menu.setSelectedIndex(chosenIndex);
        this.x = xPos * Settings.scale;
        this.y = yPos * Settings.scale;
        this.parent = p;

        layer = layers;
        layers++;
    }

    @Override
    public void render(SpriteBatch sb) {
        menu.render(sb, x, y);
    }

    @Override
    public void update() {
        if (active != null && active != this) {
            return;
        }
        menu.update();
        if (menu.isOpen) {
            active = this;
        } else if (active == this) {
            active = null;
        }
    }

    @Override
    public int renderLayer() {
        return 2 + layers - layer;
    }

    @Override
    public int updateOrder() {
        return 0;
    }

    @Override
    public void changedSelectionTo(DropdownMenu dropdownMenu, int i, String s) {
        if (dropdownMenu == menu) {
            selectionFunc.accept(i);
        }
    }

    @Override
    public void set(float xPos, float yPos) {
        this.x = xPos * Settings.scale;
        this.y = yPos * Settings.scale;
    }

    @Override
    public void setX(float xPos) {
        this.x = xPos * Settings.scale;
    }

    @Override
    public void setY(float yPos) {
        this.y = yPos * Settings.scale;
    }

    @Override
    public float getX() {
        return this.x / Settings.scale;
    }

    @Override
    public float getY() {
        return this.y / Settings.scale;
    }
}
