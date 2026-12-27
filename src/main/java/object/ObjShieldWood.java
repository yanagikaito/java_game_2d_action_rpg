package object;

import entity.Entity;
import entity.type.ShieldType;
import frame.FrameApp;
import game.LanguageManager;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class ObjShieldWood extends Entity {

    private GameWindow gameWindow;
    private LanguageManager languageManager;

    public ObjShieldWood(GameWindow gameWindow) {
        super(gameWindow);
        this.gameWindow = gameWindow;
        this.languageManager = gameWindow.getLanguageManager();
        setType(new ShieldType());
        setName(languageManager.tr("item.wood_shield"));
        setDefenseValue(1);
        setDescription("[" + getName() + "]\n" + languageManager.tr("item.wood_shield.desc"));
        setPrice(75);
        try {

            BufferedImage raw = ImageIO.read(getClass().getClassLoader().getResourceAsStream("object/shield-wood.gif"));
            setImage(raw, FrameApp.getTileSize());

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public int getPrice() {
        return 75;
    }
}