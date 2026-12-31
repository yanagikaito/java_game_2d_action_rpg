package event;

import frame.FrameApp;
import player.Player;
import tile.TileManager;
import window.GameWindow;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static frame.FrameApp.getMaxWorldCol;
import static frame.FrameApp.getMaxWorldRow;

public class EventHandler {

    private final GameWindow gameWindow;
    private final EventRect[][] eventRect;
    private boolean canTouchEvent = true;
    private int previousEventX;
    private int previousEventY;

    // 風ワープ先タイル座標
    private static final int WIND_WARP_DEST_COL = 23;
    private static final int WIND_WARP_DEST_ROW = 5;

    // 風ワープ（グニャグニャ歪み＋フェードアウト／フェードイン）用フィールド
    private BufferedImage transitionSnapshot;
    private boolean windWarpActive = false;
    private int pendingMapId = -1;
    private boolean onTransition = false;
    private boolean fadingOut = false;
    private int frameCount = 0;
    private float alpha = 0f;
    private int warpCooldownFrames = 0;
    private static final int TRANSITION_DURATION = 45; // 60FPSで約0.75秒
    private static final int WARP_COOLDOWN_DURATION = 30; // 到着直後の再発動防止

    public EventHandler(GameWindow gameWindow) {
        this.gameWindow = gameWindow;

        eventRect = new EventRect[getMaxWorldCol()][getMaxWorldRow()];

        // バグを防ぐため for文 で安全に初期化
        for (int col = 0; col < getMaxWorldCol(); col++) {
            for (int row = 0; row < getMaxWorldRow(); row++) {
                eventRect[col][row] = new EventRect();
                // 当たり判定を少し広めに設定
                eventRect[col][row].x = 10;
                eventRect[col][row].y = 10;
                eventRect[col][row].width = 28;
                eventRect[col][row].height = 28;
                eventRect[col][row].eventRectDefaultX = eventRect[col][row].x;
                eventRect[col][row].eventRectDefaultY = eventRect[col][row].y;
            }
        }
    }

    public void checkEvent() {
        if (gameWindow == null || gameWindow.getPlayer() == null) {
            return;
        }

        // 遷移中またはクールダウン中は新規イベント・再ワープを止める
        if (onTransition || warpCooldownFrames > 0) {
            return;
        }

        int tileSize = FrameApp.getTileSize();
        Player player = gameWindow.getPlayer();

        // イベント発生後の距離チェック
        int xDistance = Math.abs(player.getWorldX() - previousEventX);
        int yDistance = Math.abs(player.getWorldY() - previousEventY);
        if (Math.max(xDistance, yDistance) > tileSize) {
            canTouchEvent = true;
        }

        if (canTouchEvent) {
            if (hit(25, 13, "up")) {
                // gameWindow.getPlayer().startSleeping();
            }
        }

        // 足元のタイル（2次元配列 [col][row]）が WIND_TILE_ID (30) なら風ワープ開始
        int col = (player.getWorldX() + tileSize / 2) / tileSize;
        int row = (player.getWorldY() + tileSize / 2) / tileSize;
        TileManager tileManager = gameWindow.getTileManager();
        int mapIndex = gameWindow.getCurrentMapIndex();

        if (tileManager != null && tileManager.getMapTileNum() != null && isInsideWorld(col, row)) {
            int tileNum = tileManager.getMapTileNum()[col][row];
            if (tileNum == TileManager.WIND_TILE_ID) {
                canTouchEvent = false;
                previousEventX = player.getWorldX();
                previousEventY = player.getWorldY();
                int targetMapId = resolveWindWarpTargetMapId(mapIndex);
                triggerWindWarp(targetMapId);
            }
        }
    }

    private boolean isInsideWorld(int col, int row) {
        return col >= 0 && col < getMaxWorldCol() && row >= 0 && row < getMaxWorldRow();
    }

    private int resolveWindWarpTargetMapId(int currentMapIndex) {
        return (currentMapIndex == TileManager.MEADOW_TILE_ID) ? 2 : TileManager.MEADOW_TILE_ID;
    }

    public boolean hit(int col, int row, String reqDirection) {
        int tileSize = FrameApp.getTileSize();
        boolean hit = false;
        Player player = gameWindow.getPlayer();

        player.getSolidArea().x = player.getWorldX() + player.getSolidArea().x;
        player.getSolidArea().y = player.getWorldY() + player.getSolidArea().y;
        eventRect[col][row].x = col * tileSize + eventRect[col][row].x;
        eventRect[col][row].y = row * tileSize + eventRect[col][row].y;

        if (player.getSolidArea().intersects(eventRect[col][row]) && !eventRect[col][row].eventDone) {
            if (player.getDirection().contentEquals(reqDirection) || reqDirection.contentEquals("どれか")) {
                hit = true;
                previousEventX = player.getWorldX();
                previousEventY = player.getWorldY();
            }
        }

        player.getSolidArea().x = player.getSolidAreaDefaultX();
        player.getSolidArea().y = player.getSolidAreaDefaultY();
        eventRect[col][row].x = eventRect[col][row].eventRectDefaultX;
        eventRect[col][row].y = eventRect[col][row].eventRectDefaultY;

        return hit;
    }

    /**
     * WIND_TILE_ID (30) を踏んだときに呼び出す風ワープ遷移の開始処理。
     */

    public void triggerWindWarp(int targetMapId) {
        if (onTransition) {
            return;
        }
        this.pendingMapId = targetMapId;
        this.windWarpActive = true;
        this.onTransition = true;
        this.fadingOut = true;
        this.frameCount = 0;
        this.alpha = 0f;

        // 現在の画面をスナップショットとして退避
        int w = Math.max(1, gameWindow.getWidth());
        int h = Math.max(1, gameWindow.getHeight());
        transitionSnapshot = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D snapG = transitionSnapshot.createGraphics();
        gameWindow.paint(snapG); // 再帰になる場合は盤面描画専用メソッドへ差し替え
        snapG.dispose();
    }

    /**
     * フェードアウト／フェードインを含むマップ遷移エフェクトを更新。
     * GameWindow 側のループから毎フレーム呼び出す。
     */

    public void updateTransition() {
        if (warpCooldownFrames > 0) {
            warpCooldownFrames--;
        }

        if (!onTransition) {
            return;
        }

        frameCount++;
        float progress = Math.min(1f, frameCount / (float) TRANSITION_DURATION);

        if (fadingOut) {
            alpha = progress;

            if (frameCount >= TRANSITION_DURATION) {
                gameWindow.changeMap(pendingMapId);

                // ワープ先座標 (23, 5) へプレイヤーを移動
                Player player = gameWindow.getPlayer();
                if (player != null) {
                    int tileSize = FrameApp.getTileSize();
                    int destX = WIND_WARP_DEST_COL * tileSize;
                    int destY = WIND_WARP_DEST_ROW * tileSize;
                    player.setWorldX(destX);
                    player.setWorldY(destY);
                    previousEventX = destX;
                    previousEventY = destY;
                    canTouchEvent = false;
                }

                fadingOut = false;
                frameCount = 0;
            }
        } else {
            alpha = 1f - progress;

            if (frameCount >= TRANSITION_DURATION) {
                alpha = 0f;
                onTransition = false;
                windWarpActive = false;
                transitionSnapshot = null;
                frameCount = 0;
                warpCooldownFrames = WARP_COOLDOWN_DURATION;
            }
        }
    }

    /**
     * 通常のゲーム描画のあとに呼び出すオーバーレイ描画。
     */

    public void drawTransitionOverlay(Graphics2D g2) {
        if (!onTransition || g2 == null) {
            return;
        }

        int width = gameWindow.getWidth();
        int height = gameWindow.getHeight();

        // 風ワープ中かつフェードアウト前半は、退避画像を横スライスで波打たせる
        if (windWarpActive && fadingOut && transitionSnapshot != null) {
            int sw = transitionSnapshot.getWidth();
            int shTotal = transitionSnapshot.getHeight();
            int sliceH = 6;
            float amp = 28f * alpha;
            float freq = 0.045f;
            float phase = frameCount * 0.35f;

            Composite oldComp = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, 1f - alpha * 0.45f)));

            for (int y = 0; y < shTotal; y += sliceH) {
                int sh = Math.min(sliceH, shTotal - y);
                int dx = (int) Math.round(Math.sin(y * freq + phase) * amp);
                g2.drawImage(
                        transitionSnapshot,
                        dx, y, dx + sw, y + sh,
                        0, y, sw, y + sh,
                        null
                );
            }
            g2.setComposite(oldComp);
        }

        // フェードアウト／フェードインの暗転膜
        Composite oldComp = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, width, height);
        g2.setComposite(oldComp);
    }

    public boolean isOnTransition() {
        return onTransition;
    }

    public void setPreviousEventX(int previousEventX) {
        this.previousEventX = previousEventX;
    }

    public void setPreviousEventY(int previousEventY) {
        this.previousEventY = previousEventY;
    }

    public void setCanTouchEvent(boolean canTouchEvent) {
        this.canTouchEvent = canTouchEvent;
    }
}