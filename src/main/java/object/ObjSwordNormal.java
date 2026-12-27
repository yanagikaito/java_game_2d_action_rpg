package object;

import entity.Entity;
import entity.type.SwordType;
import frame.FrameApp;
import game.LanguageManager;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class ObjSwordNormal extends Entity {

    private GameWindow gameWindow;
    private LanguageManager languageManager;

    public ObjSwordNormal(GameWindow gameWindow) {
        super(gameWindow);
        this.gameWindow = gameWindow;
        this.languageManager = gameWindow.getLanguageManager();
        setType(new SwordType());
        setName(languageManager.tr("item.normal_sword"));
        setAttackValue(1);
        setKnockBackPower(2);
        setDescription("[" + getName() + "]\n" + languageManager.tr("item.normal_sword.desc"));
        setPrice(100);
        try {

            BufferedImage raw = ImageIO.read(getClass().getClassLoader().getResourceAsStream("object/sword-normal.gif"));
            setImage(raw, FrameApp.getTileSize());

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public int getPrice() {
        return 100;
    }
}