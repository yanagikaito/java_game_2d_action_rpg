package object;

import entity.Entity;
import entity.type.GreenPotionType;
import frame.FrameApp;
import game.LanguageManager;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class ObjGreenPotion extends Entity {

    private GameWindow gameWindow;
    private LanguageManager languageManager;
    private int healAmount = 20;

    public ObjGreenPotion(GameWindow gameWindow) {
        super(gameWindow);
        this.gameWindow = gameWindow;
        this.languageManager = gameWindow.getLanguageManager();
        setType(new GreenPotionType());
        setName(languageManager.tr("item.green_potion"));
        setDescription("[" + getName() + "]\n" + languageManager.tr("item.green_potion.desc"));
        setPrice(10);
        setMaxStack(99);
        setAmount(1);
        setStackable(true);
        try {

            BufferedImage raw = ImageIO.read(getClass().getClassLoader().getResourceAsStream("object/green-potion.gif"));
            setImage(raw, FrameApp.getTileSize());

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void draw(Graphics2D g2) {

        int screenX = getWorldX() - gameWindow.getPlayer().getWorldX() + gameWindow.getPlayer().getScreenX();
        int screenY = getWorldY() - gameWindow.getPlayer().getWorldY() + gameWindow.getPlayer().getScreenY();

        g2.drawImage(this.getImage(), screenX, screenY, null);
    }

    public int getHealAmount() {
        return healAmount;
    }

    public int getPrice() {
        return 10;
    }
}