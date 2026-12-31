package tile;

import db.DbManager;
import entity.particle.WaterEffectManager;
import entity.particle.WaterSplash;
import frame.FrameApp;
import window.GameWindow;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TileManager {

    private GameWindow gameWindow;

    private Tile[] tiles;

    private int[][] mapTileNum;

    public static final int MEADOW_TILE_ID = 1;
    public static final int WATER_TILE_ID = 2;
    public static final int TREE_TILE_ID = 4;
    public static final int HUT_TILE_ID = 6;
    public static final int FOREST_TILE_ID = 9;
    public static final int CRAB_GUARDIAN_BOSS_TILE = 11;
    public static final int STAIRS_DOWN_TILE_ID = 12;
    public static final int STAIRS_UP_TILE_ID = 13;
    public static final int GREEN_GOBLIN_BOSS_TILE = 23;
    public static final int FOREST_TRANSITION_ID = 24;
    public static final int INFERNO_ROCK_BOSS_TILE = 26;
    public static final int DESERT_TRANSITION_ID = 28;
    public static final int DESERT_ENTRANCE_ID = 29;
    public static final int WIND_TILE_ID = 30;

    // 水アニメ関連
    private BufferedImage[] waterFrames;
    private BufferedImage waterTexture; // 繰り返し描画用（フレーム0をベース）
    private double waterAnimTime = 0.0;
    private final double waterFrameTime = 0.12; // 秒
    private double waterOffsetX = 0.0;
    // 1秒間に30px
    private double waterSpeed = 30.0;

    private WaterEffectManager waterEffectManager;

    // 渦巻く気流タイル関連
    private BufferedImage[] windFrames;
    private BufferedImage windTexture;
    private double windAnimTime = 0.0;
    private final double windFrameTime = 0.12;
    private double windAngle = 0.0;

    // パーティクル（しぶき）
    private final List<WaterSplash> waterParticles = new ArrayList<>();
    private final int maxParticles = 120; // 上限

    public TileManager(GameWindow gameWindow) {
        this.gameWindow = gameWindow;
        tiles = new Tile[31];
        mapTileNum = new int[FrameApp.getMaxWorldCol()][FrameApp.getMaxWorldRow()];
        loadTileImages();
        loadMap(1);
    }

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= FrameApp.getMaxWorldRow() || y < 0 || y >= FrameApp.getMaxWorldCol()) {
            return true;
        }
        int tileId = mapTileNum[y][x];
        return tileId == TREE_TILE_ID;
    }

    private void loadTileImages() {

        try {

            tiles[0] = new Tile();
            tiles[0].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/earth.png"));
            tiles[0].bombCollision = true;
            tiles[0].potCollision = true;
            tiles[0].rockCollision = true;

            tiles[1] = new Tile();
            tiles[1].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/meadow.png"));

            // 水アニメフレーム読み込み（4フレーム）
            tiles[2] = new Tile();
            waterFrames = new BufferedImage[4];
            waterFrames[0] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/water_0.png"));
            waterFrames[1] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/water_1.png"));
            waterFrames[2] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/water_2.png"));
            waterFrames[3] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/water_3.png"));
            waterTexture = waterFrames[0]; // ベーステクスチャ

            tiles[3] = new Tile();
            tiles[3].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/sand.png"));
            tiles[3].bombCollision = true;
            tiles[3].potCollision = true;
            tiles[3].rockCollision = true;

            tiles[4] = new Tile();
            tiles[4].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/tree.png"));
            tiles[4].collision = true;
            tiles[4].bombCollision = true;
            tiles[4].potCollision = true;
            tiles[4].rockCollision = true;
            tiles[4].chickenCollision = true;

            tiles[5] = new Tile();
            tiles[5].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/wall.png"));
            tiles[5].collision = true;

            tiles[6] = new Tile();
            tiles[6].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/hut.png"));

            tiles[7] = new Tile();
            tiles[7].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/floor.png"));

            tiles[8] = new Tile();
            tiles[8].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/table.png"));
            tiles[8].collision = true;

            tiles[9] = new Tile();
            tiles[9].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/forest.png"));

            tiles[10] = new Tile();
            tiles[10].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/tree‑stump.png"));
            tiles[10].collision = true;
            tiles[10].bombCollision = true;
            tiles[10].potCollision = true;
            tiles[10].rockCollision = true;
            tiles[10].chickenCollision = true;

            tiles[11] = new Tile();
            tiles[11].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-floor.png"));

            tiles[12] = new Tile();
            tiles[12].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/stairs-down.png"));

            tiles[13] = new Tile();
            tiles[13].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/stairs-up.png"));

            tiles[14] = new Tile();
            tiles[14].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall_down.png"));
            tiles[14].collision = true;

            tiles[15] = new Tile();
            tiles[15].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall-corner-slanted-1.png"));
            tiles[15].collision = true;

            tiles[16] = new Tile();
            tiles[16].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall-corner-slanted-2.png"));
            tiles[16].collision = true;

            tiles[17] = new Tile();
            tiles[17].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall-corner-slanted-3.png"));
            tiles[17].collision = true;

            tiles[18] = new Tile();
            tiles[18].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall-corner-slanted-4.png"));
            tiles[18].collision = true;

            tiles[19] = new Tile();
            tiles[19].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall_left.png"));
            tiles[19].collision = true;

            tiles[20] = new Tile();
            tiles[20].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall_right.png"));
            tiles[20].collision = true;

            tiles[21] = new Tile();
            tiles[21].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cave-wall_up.png"));
            tiles[21].collision = true;

            tiles[22] = new Tile();
            tiles[22].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("object/bed.gif"));
            tiles[22].collision = true;

            tiles[23] = new Tile();
            tiles[23].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/mossy_turf.png"));

            tiles[24] = new Tile();
            tiles[24].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/forest_transition.png"));

            tiles[25] = new Tile();
            tiles[25].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/primeval_tree.png"));
            tiles[25].collision = true;

            tiles[26] = new Tile();
            tiles[26].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/desert_sand.png"));

            tiles[27] = new Tile();
            tiles[27].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/cactus_flower.png"));
            tiles[27].collision = true;

            tiles[28] = new Tile();
            tiles[28].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/desert_transition.png"));

            tiles[29] = new Tile();
            tiles[29].image = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/desert_entrance.png"));

            tiles[30] = new Tile();
            windFrames = new BufferedImage[20];
            windFrames[0] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-1.png"));
            windFrames[1] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-2.png"));
            windFrames[2] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-3.png"));
            windFrames[3] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-4.png"));
            windFrames[4] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-5.png"));
            windFrames[5] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-6.png"));
            windFrames[6] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-7.png"));
            windFrames[7] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-8.png"));
            windFrames[8] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-9.png"));
            windFrames[9] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-10.png"));
            windFrames[10] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-11.png"));
            windFrames[11] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-12.png"));
            windFrames[12] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-13.png"));
            windFrames[13] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-14.png"));
            windFrames[14] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-15.png"));
            windFrames[15] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-16.png"));
            windFrames[16] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-17.png"));
            windFrames[17] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-18.png"));
            windFrames[18] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-19.png"));
            windFrames[19] = ImageIO.read(getClass().getClassLoader().getResourceAsStream("tile/warp/tile_wind_altar_warp-20.png"));
            windTexture = windFrames[0];
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void loadMap(int mapId) {
        try (Connection conn = DbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT x, y, tile_id FROM map_tile WHERE map_id = ?"
             )) {
            ps.setInt(1, mapId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int x = rs.getInt("x");
                    int y = rs.getInt("y");
                    int tileId = rs.getInt("tile_id");
                    mapTileNum[x][y] = tileId;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * 毎フレーム呼び出してタイルアニメ等を更新する
     *
     * @param deltaSeconds 前フレームからの経過時間（秒）
     */

    public void update(double deltaSeconds) {

        // 水アニメ更新
        if (waterFrames != null && waterFrames.length > 0) {
            waterAnimTime += deltaSeconds;
            int waterFrameIndex = (int) (waterAnimTime / waterFrameTime) % waterFrames.length;
            waterTexture = waterFrames[waterFrameIndex];
        }
        if (waterTexture != null) {
            waterOffsetX = (waterOffsetX + waterSpeed * deltaSeconds) % waterTexture.getWidth();
        }

        // 渦巻く気流アニメ更新（台は固定・中心だけ回転）
        if (windFrames != null && windFrames.length > 0) {
            windAnimTime += deltaSeconds;
            int windFrameIndex = (int) (windAnimTime / windFrameTime) % windFrames.length;
            windTexture = windFrames[windFrameIndex];
        }

        // パーティクル更新（後方から削除）
        for (int i = waterParticles.size() - 1; i >= 0; i--) {
            WaterSplash p = waterParticles.get(i);
            p.update(deltaSeconds);
            if (!p.isAlive()) waterParticles.remove(i);
        }
        while (waterParticles.size() > maxParticles) waterParticles.remove(0);

        // WaterEffectManager があれば更新（foot エフェクト等）
        if (waterEffectManager != null) {
            waterEffectManager.update(deltaSeconds);
        }
    }

    public void draw(Graphics2D g2) {

        // タイル描画（通常）
        for (int row = 0; row < FrameApp.getMaxWorldRow(); row++) {
            for (int col = 0; col < FrameApp.getMaxWorldCol(); col++) {
                int tileNum = mapTileNum[col][row];
                if (tileNum < 0 || tileNum >= tiles.length || tiles[tileNum] == null) continue;

                int worldX = col * FrameApp.getTileSize();
                int worldY = row * FrameApp.getTileSize();

                int screenX = worldX - gameWindow.getPlayer().getWorldX() + gameWindow.getPlayer().getScreenX();
                int screenY = worldY - gameWindow.getPlayer().getWorldY() + gameWindow.getPlayer().getScreenY();

                if (worldX > gameWindow.getPlayer().getWorldX() - gameWindow.getPlayer().getScreenX() &&
                        worldX < gameWindow.getPlayer().getWorldX() + gameWindow.getPlayer().getScreenX() &&
                        worldY > gameWindow.getPlayer().getWorldY() - gameWindow.getPlayer().getScreenY() &&
                        worldY < gameWindow.getPlayer().getWorldY() + gameWindow.getPlayer().getScreenY()) {

                    g2.drawImage(tiles[tileNum].image, screenX, screenY,
                            FrameApp.getTileSize(), FrameApp.getTileSize(), null);
                }
                g2.drawImage(tiles[tileNum].image, screenX, screenY,
                        FrameApp.getTileSize(), FrameApp.getTileSize(), null);
            }
        }

        int tileSize = FrameApp.getTileSize();
        int viewX = gameWindow.getPlayer().getWorldX() - gameWindow.getPlayer().getScreenX();
        int viewY = gameWindow.getPlayer().getWorldY() - gameWindow.getPlayer().getScreenY();
        int viewW = gameWindow.getWidth();
        int viewH = gameWindow.getHeight();


        // waterTexture があれば水領域だけにテクスチャを敷く
        if (waterTexture != null) {
            int texW = waterTexture.getWidth();
            int texH = waterTexture.getHeight();
            double baseOffset = waterOffsetX;

            Shape oldClip = g2.getClip();
            for (int row = 0; row < FrameApp.getMaxWorldRow(); row++) {
                for (int col = 0; col < FrameApp.getMaxWorldCol(); col++) {
                    int tileNum = mapTileNum[col][row];
                    if (tileNum != WATER_TILE_ID) continue;

                    int worldX = col * tileSize;
                    int worldY = row * tileSize;

                    if (worldX + tileSize < viewX || worldX > viewX + viewW ||
                            worldY + tileSize < viewY || worldY > viewY + viewH) continue;

                    int screenX = worldX - viewX;
                    int screenY = worldY - viewY;

                    g2.setClip(screenX, screenY, tileSize, tileSize);

                    int alignedX = Math.floorMod((int) Math.round(worldX + baseOffset), texW);
                    int startX = screenX - alignedX - texW;
                    for (int x = startX; x < screenX + tileSize; x += texW) {
                        for (int y = screenY - texH; y < screenY + tileSize; y += texH) {
                            g2.drawImage(waterTexture, x, y, null);
                        }
                    }
                }
            }
            g2.setClip(oldClip);
        }

        // windTexture
        if (windTexture != null) {

            Shape oldClip = g2.getClip();
            Object oldInterp = g2.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            for (int row = 0; row < FrameApp.getMaxWorldRow(); row++) {
                for (int col = 0; col < FrameApp.getMaxWorldCol(); col++) {
                    if (mapTileNum[col][row] != WIND_TILE_ID) continue;

                    int worldX = col * tileSize;
                    int worldY = row * tileSize;
                    if (worldX + tileSize < viewX || worldX > viewX + viewW ||
                            worldY + tileSize < viewY || worldY > viewY + viewH) continue;

                    int screenX = worldX - viewX;
                    int screenY = worldY - viewY;

                    // 固定の土台を描いて黒背景を防ぐ
                    if (tiles[MEADOW_TILE_ID] != null && tiles[MEADOW_TILE_ID].image != null) {
                        g2.drawImage(tiles[MEADOW_TILE_ID].image, screenX, screenY, tileSize, tileSize, null);
                    }

                    // タイル枠内にクリップし、角の隙間が出ないよう少し大きめに回転描画
                    g2.setClip(screenX, screenY, tileSize, tileSize);

                    double cx = screenX + tileSize / 2.0;
                    double cy = screenY + tileSize / 2.0;
                    // 回転時の角欠け防止
                    double drawSize = tileSize * 1.15;

                    var oldTx = g2.getTransform();
                    g2.translate(cx, cy);
                    g2.rotate(windAngle);
                    g2.drawImage(
                            windTexture,
                            (int) Math.round(-drawSize / 2.0),
                            (int) Math.round(-drawSize / 2.0),
                            (int) Math.round(drawSize),
                            (int) Math.round(drawSize),
                            null
                    );
                    g2.setTransform(oldTx);
                    g2.setClip(oldClip);
                }
            }

            if (oldInterp != null) {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
            }
        }

        // パーティクル描画（しぶき）
        for (WaterSplash p : waterParticles) {
            p.draw(g2, viewX, viewY);
        }

        if (waterEffectManager != null) {
            waterEffectManager.draw(g2, viewX, viewY);
        }
    }

    public void spawnSplashAt(double worldX, double worldY, int count) {
        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians(60 + Math.random() * 60 - 30);
            double speed = 40 + Math.random() * 120;
            double vx = Math.cos(angle) * speed * (Math.random() < 0.5 ? -1 : 1);
            double vy = -Math.sin(angle) * speed;
            double px = worldX + (Math.random() - 0.5) * FrameApp.getTileSize() * 0.5;
            double py = worldY + (Math.random() - 0.5) * FrameApp.getTileSize() * 0.5;
            double life = 0.4 + Math.random() * 0.6;

            WaterSplash s = new WaterSplash(px, py, vx, vy, life);
            waterParticles.add(s);

            // デバッグログ
            System.out.println("TileManager.spawnSplashAt added splash px=" + px + " py=" + py + " vx=" + vx + " vy=" + vy + " life=" + life);
        }
    }

    // マップ読み込み後のタイルIDを取得
    public int getTileIdAt(int col, int row) {
        if (col < 0 || col >= mapTileNum.length ||
                row < 0 || row >= mapTileNum[0].length) {
            return -1;
        }
        return mapTileNum[col][row];
    }

    public Tile[] getTiles() {
        return tiles;
    }

    public int[][] getMapTileNum() {
        return mapTileNum;
    }

    public void setWaterEffectManager(WaterEffectManager manager) {
        this.waterEffectManager = manager;
    }

    public WaterEffectManager getWaterEffectManager() {
        return this.waterEffectManager;
    }
}