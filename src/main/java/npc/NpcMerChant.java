package npc;

import entity.Entity;
import entity.type.*;
import frame.FrameApp;
import game.GameState;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;

public class NpcMerChant extends Entity {

    private GameWindow gameWindow;
    private static final String[] DIRECTIONS = {"up", "down", "left", "right"};
    private static final int SPRITE_COUNT = 3;
    private BufferedImage[][] sprites = new BufferedImage[DIRECTIONS.length][SPRITE_COUNT];
    private String[] dialoguesJa = new String[0];
    private String[] dialoguesEn = new String[0];
    private int dialogueIndex = 0;
    private String eventId;

    public NpcMerChant(GameWindow gameWindow, db.MapEvent ev) {
        super(gameWindow);
        if (ev != null) {
            this.eventId = String.valueOf(ev.getId());
            applyMapEvent(ev);
        }
        this.gameWindow = gameWindow;
        setType(new NpcMerChantType());
        setDirection("down");
        setSpeed(0);
        loadNPCImages();
        setItems();
    }

    public void loadNPCImages() {

        setSprites(sprites);
        try {
            int tileSize = FrameApp.getTileSize();
            for (int dir = 0; dir < DIRECTIONS.length; dir++) {
                for (int i = 0; i < SPRITE_COUNT; i++) {
                    BufferedImage original = ImageIO.read(
                            getClass().getClassLoader()
                                    .getResourceAsStream("npc/merchant-" + DIRECTIONS[dir] + "-" + (i + 1) + ".png"));
                    BufferedImage processed = createImage(original, tileSize, tileSize);
                    sprites[dir][i] = processed;
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void update() {
        // 勝手に歩き回ったりランダムに向きを変えないため
    }

    public void applyMapEvent(db.MapEvent ev) {
        if (ev == null) return;

        // eventId 等の基本情報
        if (ev.getId() != null) this.eventId = ev.getId();
        this.setName(ev.getName());
        this.setTrigger(ev.getTrigger());

        // JA
        java.util.List<String> dlg = ev.getDialogues();
        dialoguesJa = (dlg == null) ? new String[0] : dlg.toArray(new String[0]);

        // EN（空・未設定なら JA にフォールバック）
        java.util.List<String> dlgEn = ev.getDialoguesEn();
        dialoguesEn = (dlgEn == null || dlgEn.isEmpty())
                ? dialoguesJa
                : dlgEn.toArray(new String[0]);

        syncDialogueLanguage();
    }

    private void syncDialogueLanguage() {
        String[] target = isEnglish() ? dialoguesEn : dialoguesJa;
        if (target != null && target.length > 0) {
            setDialogueArray(target);
        }
    }

    private boolean isEnglish() {
        GameWindow gw = getGameWindow();
        if (gw == null || gw.getLanguageManager() == null) return false;
        return gw.getLanguageManager().isEnglish();
    }

    public void setItems() {

        System.out.println("NpcMerChant: setItems() called");

        ArrayList<Entity> items = new ArrayList<>();

        System.out.println("gameWindow = " + gameWindow);

        // EntityFactory を取得して経由させる
        var factory = gameWindow.getEntityFactory();

        items.add(factory.create(new SwordType()));
        items.add(factory.create(new ShieldType()));
        items.add(factory.create(new RedPotionType()));
        items.add(factory.create(new GreenPotionType()));
        items.add(factory.create(new BluePotionType()));

        System.out.println("Items created: " + items.size());
        for (Entity item : items) {
            System.out.println(" - " + item + " | type=" + item.getType());
        }

        setInventory(items);
    }

    @Override
    public void speak() {

        GameWindow gameWindow = getGameWindow();
        super.speak();
        gameWindow.setGameState(GameState.TRADE);

        gameWindow.getUi().setNpc(this);

    }

    public String getNextDialogue() {
        if (dialogueIndex < getDialogue().length) {
            return getDialogue()[dialogueIndex++];
        } else {
            resetDialogue();
            return null;
        }
    }

    @Override
    public ArrayList<Entity> getShopItems() {
        ArrayList<Entity> items = new ArrayList<>();
        var factory = gameWindow.getEntityFactory();
        items.add(factory.create(new SwordType()));
        items.add(factory.create(new ShieldType()));
        items.add(factory.create(new RedPotionType()));
        items.add(factory.create(new GreenPotionType()));
        items.add(factory.create(new BluePotionType()));
        return items;
    }

    public void resetDialogue() {
        dialogueIndex = 0;
    }

    private BufferedImage createImage(BufferedImage original, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = result.createGraphics();
        g2.drawImage(original, 0, 0, width, height, null);
        g2.dispose();
        return result;
    }
}