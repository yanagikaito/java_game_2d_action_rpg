package npc;

import entity.Entity;
import entity.type.NpcMalonyChickenType;
import frame.FrameApp;
import game.LanguageManager;
import map.GameMap;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class NpcMalonyChicken extends Entity {

    private static final String[] DIRECTIONS = {"up", "down", "left", "right"};
    private static final int SPRITE_COUNT = 3;
    private BufferedImage[][] sprites = new BufferedImage[DIRECTIONS.length][SPRITE_COUNT];
    private String[] dialoguesJa = new String[0];
    private String[] dialoguesEn = new String[0];
    private int questRewardCoins = 100;
    // 会話が終わって選択肢を出したか
    private boolean questOffered = false;
    // プレイヤーの選択待ち中か（UI と連携）
    private boolean awaitingChoice = false;
    // プレイヤーがクエストを受けたか
    private boolean questAccepted = false;
    // クエストが完了して報酬を渡したか
    private boolean questCompleted = false;

    private String eventId;

    private db.MapEvent ev;

    private LanguageManager languageManager;

    public NpcMalonyChicken(GameWindow gameWindow, db.MapEvent ev) {
        super(gameWindow);
        this.ev = ev;
        this.languageManager = gameWindow.getLanguageManager();
        if (ev != null) {
            this.eventId = String.valueOf(ev.getId());
            applyMapEvent(ev);
        }
        setType(new NpcMalonyChickenType());
        setDirection("right");
        setSpeed(0);
        loadNPCImages();
    }

    public void loadNPCImages() {
        setSprites(sprites);
        try {
            int tileSize = FrameApp.getTileSize();
            for (int dir = 0; dir < DIRECTIONS.length; dir++) {
                for (int i = 0; i < SPRITE_COUNT; i++) {
                    BufferedImage original = ImageIO.read(
                            getClass().getClassLoader()
                                    .getResourceAsStream("npc/malonyChicken-" + DIRECTIONS[dir] + "-" + (i + 1) + ".png"));
                    BufferedImage processed = createImage(original, tileSize, tileSize);
                    sprites[dir][i] = processed;
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void applyMapEvent(db.MapEvent ev) {
        if (ev == null) return;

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

        this.questOffered = ev.isQuestOffered();
        this.questAccepted = ev.isQuestAccepted();
        this.questCompleted = ev.isQuestCompleted();
        if (ev.getMeta() != null && ev.getMeta().get("reward") instanceof Number) {
            this.questRewardCoins = ((Number) ev.getMeta().get("reward")).intValue();
        }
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

    private String tr(String key, String jaFallback, String enFallback) {
        GameWindow gw = getGameWindow();
        if (gw != null && gw.getLanguageManager() != null) {
            String translated = gw.getLanguageManager().tr(key);
            if (translated != null && !translated.isBlank() && !translated.equals(key)) {
                return translated;
            }
        }
        return isEnglish() ? enFallback : jaFallback;
    }

    @Override
    public void update() {

        if (questAccepted && !questCompleted) {
            checkCoopObjective();
        }
    }

    /**
     * 定期チェック用：クエスト受注中かつ未完了ならかごのニワトリ数を確認する
     */

    public void checkCoopObjective() {
        GameMap map = getGameWindow().getCurrentMap();
        int current = map.countChickens();
        if (!questAccepted || questCompleted) return;
        getGameWindow().getUi().setCurrentDialogueMessage(languageManager.tr("quest.malony.remaining") +
                current + languageManager.tr("quest.malony.remaining_suffix"));
        if (current <= 0) {
            onQuestObjectiveCompleted();
        }
    }

    @Override
    public void speak() {

        syncDialogueLanguage();

        if (getGameWindow() == null || getGameWindow().getPlayer() == null) {
            showDialogueAndAdvance();
            return;
        }

        // プレイヤーの方を向く
        String playerDir = getGameWindow().getPlayer().getDirection();
        setDirection(getOppositeDirection(playerDir));

        // 1. クエスト完了済みの場合
        if (questCompleted) {
            getGameWindow().getUi().setCurrentDialogueMessage(languageManager.tr("quest.malony.completed_talk"));
            return;
        }

        // 2. クエスト進行中の場合（かごの達成チェック＆報告）
        if (questAccepted) {
            checkCoopObjective(); // この中で完了判定やメッセージ変更を行う
            return;
        }

        // 3. クエスト未受注（受託前）の場合
        // まだダイアログ（セリフ）が最後まで終わっていないなら、次のセリフを進めて表示する
        if (!isDialogueFinished()) {
            showDialogueAndAdvance();
        }
        // すでに最後のセリフまで読み終わっている状態なら、選択肢（オファー）を出す
        else {
            if (!awaitingChoice) {
                offerQuest();
            }
        }
    }

    // プレイヤー向きの逆を返すユーティリティ
    public String getOppositeDirection(String dir) {
        if (dir == null) return "down";
        switch (dir) {
            case "up":
                return "down";
            case "down":
                return "up";
            case "left":
                return "right";
            case "right":
                return "left";
            default:
                return "down";
        }
    }

    private void showDialogueAndAdvance() {

        // 選択待ち中はダイアログを進めない
        if (awaitingChoice) return;

        String[] dialogues = getDialogue();
        int dialogueIndex = getDialogueIndex();

        if (dialogues == null || dialogues.length == 0) return;

        // すでに最後のセリフまで読み終わっている場合は、ここでは何もしない（※リセットもしない）
        if (dialogueIndex >= dialogues.length) {
            return;
        }

        if (dialogues[dialogueIndex] == null) {
            dialogueIndex = 0;
            setDialogueIndex(dialogueIndex);
            return;
        }

        getGameWindow().getUi().setCurrentDialogueMessage(dialogues[dialogueIndex]);
        dialogueIndex++;
        setDialogueIndex(dialogueIndex);
    }

    // 会話が最後まで行ったかを判定するユーティリティ
    private boolean isDialogueFinished() {
        String[] dialogues = getDialogue();
        int dialogueIndex = getDialogueIndex();
        if (dialogues == null) return true;
        // 最後の要素を表示済みかどうか
        for (int i = dialogues.length - 1; i >= 0; i--) {
            if (dialogues[i] != null) {
                return dialogueIndex > i;
            }
        }
        return true;
    }

    private void offerQuest() {
        this.awaitingChoice = true;
        String title = languageManager.tr("quest.malony.choice_title");
        String[] options = new String[]{languageManager.tr("quest.malony.choice_accept"),
                languageManager.tr("quest.malony.choice_decline")};

        if (getGameWindow() != null && getGameWindow().getUi() != null) {
            getGameWindow().getUi().showChoice(title, options, this);
        }
    }

    // 断られた時の処理（次回話しかけた時にまた選択肢が出せるようにする）
    private void declineQuest() {
        this.awaitingChoice = false;
        this.questOffered = false; // フラグを戻す
        if (getGameWindow() != null && getGameWindow().getUi() != null) {
            getGameWindow().getUi().setCurrentDialogueMessage(languageManager.tr("quest.malony.decline"));
        }
    }

    /**
     * UI がプレイヤーの選択を受け取ったらこのメソッドを呼ぶこと。
     * choiceIndex: 0 = 受ける, 1 = 断る
     */

    public void onPlayerChoice(int choiceIndex) {
        if (!awaitingChoice) return;
        awaitingChoice = false;

        if (choiceIndex == 0) {
            acceptQuest();
        } else {
            declineQuest();
        }
    }

    private void acceptQuest() {
        this.questAccepted = true;
        if (this.ev != null) {
            this.ev.setQuestAccepted(true); // MapEvent側のフラグもON

            // マップモデル（またはデータベース）に最新のイベント状態を反映する
            if (getGameWindow() != null && getGameWindow().getModel() != null) {
                getGameWindow().getModel().addEvent(this.ev); // モデル内のデータを更新
                getGameWindow().getUi().setCurrentDialogueMessage(languageManager.tr("quest.malony.accepted"));
            }
        }
    }

    /**
     * クエスト完了判定（外部から呼ぶ想定）または NPC 自身がチェックして呼ぶ
     * 例: マップのかご判定処理が 10 羽を検出したらこのメソッドを呼ぶ
     */

    public void onQuestObjectiveCompleted() {

        if (!questAccepted || questCompleted) return;

        try {
            int current = getGameWindow().getPlayer().getCoin();
            getGameWindow().getPlayer().setCoin(current + questRewardCoins);
        } catch (NoSuchMethodError | NullPointerException ex) {
        }

        questCompleted = true;
        questAccepted = false;
        getGameWindow().getUi().setCurrentDialogueMessage(languageManager.tr("quest.malony.completed_title")
                + questRewardCoins + languageManager.tr("quest.malony.completed_reward"));
        getGameWindow().getSoundmanager().questChickenCompleteWAV("sound/chicken-quest-completed.wav");

    }

    private BufferedImage createImage(BufferedImage original, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = result.createGraphics();
        g2.drawImage(original, 0, 0, width, height, null);
        g2.dispose();
        return result;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }
}