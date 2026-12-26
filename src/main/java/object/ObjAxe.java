package object;

import entity.type.AxeType;
import entity.Entity;
import frame.FrameApp;
import game.LanguageManager;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class ObjAxe extends Entity {

    private GameWindow gameWindow;
    private LanguageManager languageManager;

    public ObjAxe(GameWindow gameWindow) {
        super(gameWindow);
        this.gameWindow = gameWindow;
        this.languageManager = gameWindow.getLanguageManager();
        setType(new AxeType());
        setName(languageManager.tr("item.wood_axe"));
        setAttackValue(2);
        setKnockBackPower(2);
        getAttackArea().width = 25;
        getAttackArea().height = 25;
        setDescription("[" + getName() + "]\n" + languageManager.tr("item.wood_axe.desc"));
        try {

            BufferedImage raw = ImageIO.read(getClass().getClassLoader().getResourceAsStream("object/axe.gif"));
            setImage(raw, FrameApp.getTileSize());

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void draw(Graphics2D g2) {

        int screenX = getWorldX() - gameWindow.getPlayer().getWorldX() + gameWindow.getPlayer().getScreenX();
        int screenY = getWorldY() - gameWindow.getPlayer().getWorldY() + gameWindow.getPlayer().getScreenY();

        g2.drawImage(this.getImage(), screenX, screenY, null);
    }
}