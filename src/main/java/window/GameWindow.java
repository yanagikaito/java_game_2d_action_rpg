package window;

import asset.AssetSetter;
import collision.CollisionChecker;
import db.MapModel;
import entity.Entity;
import entity.particle.WaterEffectManager;
import environment.EnvironmentManager;
import event.EventHandler;
import factory.EntityFactory;
import frame.FrameApp;
import game.GameState;
import game.Language;
import game.LanguageManager;
import map.GameMap;
import monster.MonCrabGuardian;
import monster.MonGreenGoblin;
import monster.MonInfernoRock;
import npc.NpcOldMan;
import object.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import player.Player;
import factory.FrameFactory;
import frame.GameFrame;
import key.KeyHandler;
import player.ResourceLoader;
import save.LoadManager;
import save.SaveManager;
import save.SaveMeta;
import sound.SoundManager;
import tile.Tile;
import tile.TileManager;
import tileInteractive.InteractiveTile;
import ui.UI;

import javax.swing.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static frame.FrameApp.*;
import static tile.TileManager.*;

/**
 * ゲームのメイン描画パネルを表すクラス。
 * ゲームループの管理、キー入力、マップ描画、エンティティ更新および描画を担当。
 * Window インタフェースと Runnable インタフェースを実装し、シングルトンとして扱われる。
 */

public class GameWindow extends JPanel implements Window, Runnable {

    private static final int TARGET_FPS = 60;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private static final double NANOS_PER_FRAME = (double) NANOS_PER_SECOND / TARGET_FPS;
    private volatile boolean running = false;
    private Thread gameThread;
    private static final Logger logger = LoggerFactory.getLogger(GameWindow.class);
    private GameState gameState = GameState.TITLE;
    private Language currentLanguage = Language.JA;
    private LanguageManager languageManager = new LanguageManager(this);
    private EntityFactory entityFactory = new EntityFactory(this);
    private final AtomicBoolean repaintPending = new AtomicBoolean(false);
    private KeyHandler keyHandler = new KeyHandler(this);
    private Player player = new Player(this, keyHandler, entityFactory);
    private TileManager tileManager = new TileManager(this);
    private BufferedImage[] footFrames = ResourceLoader.loadFootFrames();
    private WaterEffectManager waterEffectManager = new WaterEffectManager(footFrames);
    private CollisionChecker collisionChecker = new CollisionChecker(this);
    private AssetSetter assetSetter = new AssetSetter(this, entityFactory);
    private EventHandler eventHandler = new EventHandler(this);
    private SoundManager soundManager = new SoundManager(this);
    private GameMap currentMap = new GameMap(this);
    private EnvironmentManager environmentManager = new EnvironmentManager(this);
    private final MapModel model = new MapModel(50, 50);
    private Entity[] npc = new Entity[10];
    private Entity[] monster = new Entity[50];
    private Entity[] obj = new Entity[50];
    private InteractiveTile[] iTile = new InteractiveTile[50];
    private UI ui = new UI(this, entityFactory);
    private ArrayList<Projectile> projectileList = new ArrayList<>();
    private ArrayList<Entity> particleList = new ArrayList<>();
    public ArrayList<Entity> itemList = new ArrayList<>();
    private static GameWindow instance;
    private boolean onTransition = false;
    private boolean fadingOut = true;
    private float alpha = 0f;
    private int frameCount = 0;
    private final int TRANSITION_DURATION = 30;
    private int pendingMapId;
    private int currentMapIndex = 1;
    private boolean showHitBoxes = false;
    private boolean dialogueActive = false;
    private Map<Integer, String> mapBgmMap = new HashMap<>();
    private long lastUpdateTimeNano;
    private long loadedPlayTimeSeconds = -1L;
    // 最後にロードしたスロット（未ロードなら -1）
    private int initialLoadedSlot = -1; // 最初にロードしたスロット（未設定は -1）
    private int lastLoadedSlot = -1;    // 直前にロード/セーブしたスロット
    private int frameCounter = 0;

    private boolean bossIntroPlayed = false;
    private boolean unsavedNewGame = false;


    /**
     * GameWindow のコンストラクタ。
     */

    protected GameWindow() {
        this.setBackground(Color.BLACK);
        this.setDoubleBuffered(true);
        this.setFocusable(true);
        this.setLayout(null);
        this.addKeyListener(keyHandler);
        this.setUpGame();
    }

    /**
     * ゲーム開始時の初期配置を行います。
     */

    public void setUpGame() {

        lastUpdateTimeNano = System.nanoTime();

        tileManager.loadMap(MEADOW_TILE_ID);

        // オブジェクト類を初期化
        resetGameWorld();

        tileManager.setWaterEffectManager(waterEffectManager);
        player.setWaterEffectManager(waterEffectManager);
        gameState = GameState.TITLE;
        initMapBgm();
        getSoundmanager().stopBGM();
    }

    /**
     * マップ上のオブジェクト、NPC、モンスター、環境を再配置・初期化します。
     */

    public void resetGameWorld() {

        clearSceneState();

        if (currentMapIndex == MEADOW_TILE_ID) {

            if (currentMap != null) {
                currentMap.resetChickensState();
                currentMap.removeAllChickens();
            }

            // NPC・モンスター・ギミックの再配置
            String oldManEventId = resolveOldManEventId();
            assetSetter.setNpcOldMan(oldManEventId, 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_1a13567146a_8251", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();

            // 拾えるアイテム・オブジェクトの再配置
            assetSetter.setObjAxe();
            assetSetter.setObjLantern();
            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            assetSetter.setObjRock();

        } else if (currentMapIndex == GREEN_GOBLIN_BOSS_TILE) {

            bossIntroPlayed = false;
            clearSceneState();
            assetSetter.setObjDoor("door_plant_primeval_25_36", "door_plant_primeval_25_36", 0, 3);
            assetSetter.setObjKey("plant_primeval_key_25_42", "plant_primeval_key_25_42", 1, 3);
            assetSetter.setObjPot("pot_7_37", "pot_12_42", 2, 3);
            assetSetter.setObjChest("chest_1_44", "chest_6_44", 24, 3);
            assetSetter.setBossMonGreenGoblin();

        } else if (currentMapIndex == CRAB_GUARDIAN_BOSS_TILE) {

            bossIntroPlayed = false;
            clearSceneState();
            assetSetter.setObjStoneBlock("push_stone_block_38_1", "push_stone_block_48_10", 0, 4);
            assetSetter.setBossMonCrabGuardian();

        } else if (currentMapIndex == INFERNO_ROCK_BOSS_TILE) {

            bossIntroPlayed = false;
            clearSceneState();
            assetSetter.setBossMonInfernoRock();
        }

        // 環境・照明のセットアップ（どのマップでも lighting を null のまま残さない）
        if (environmentManager != null) {
            environmentManager.setUp();
        }
    }

    /**
     * プレイヤーのグリーンフォースのかけら所持数に応じて、
     * NPCOldMan に割り当てるイベントIDを決定します。
     */

    private String resolveOldManEventId() {
        int count = (player != null) ? player.getGreenForceFragmentCount() : -1;
        String resolved;
        if (count >= 3) {
            resolved = "ev_1a2c6c1c788_82b6"; // 3枚以上
        } else if (count == 2) {
            resolved = "ev_1a23bc1bf08_be13"; // 2枚所持
        } else if (count == 1) {
            resolved = "ev_1a1f84ed29b_6b4a"; // 1枚所持
        } else {
            resolved = "ev_19f0d3eff03_e5c1"; // 0枚
        }
        System.out.println("[OldMan] fragmentCount=" + count + " -> resolvedId=" + resolved);
        return resolved;
    }

    private void initMapBgm() {
        mapBgmMap.put(MEADOW_TILE_ID, "sound/Over_the_Cresting_Hill.wav");
        mapBgmMap.put(FOREST_TILE_ID, "sound/Beneath_The_Sunken_Boughs.wav");
        mapBgmMap.put(TileManager.HUT_TILE_ID, "sound/Beside_the_Hearth.wav");
        mapBgmMap.put(TileManager.STAIRS_UP_TILE_ID, "sound/Over_the_Cresting_Hill.wav");
        mapBgmMap.put(TileManager.FOREST_TRANSITION_ID, "sound/Over_the_Cresting_Hill.wav");
        mapBgmMap.put(STAIRS_DOWN_TILE_ID, "sound/Beneath_the_Wet_Stone.wav");
        mapBgmMap.put(DESERT_TRANSITION_ID, "sound/scorching_desert_bgm.wav");
        // 事前ロードしておく
        for (String path : mapBgmMap.values()) {
            getSoundmanager().preload(path);
        }
    }

    /**
     * シングルトンインスタンスを取得。
     *
     * @return GameWindow の唯一のインスタンス
     */

    public static synchronized GameWindow getInstance() {
        if (instance == null) {
            instance = new GameWindow();
        }
        return instance;
    }

    /**
     * ゲームループ用スレッドを安全に開始。
     *
     * <p>
     * このメソッドは {@code gameThread} が未生成または既に終了している場合にのみ新しいスレッドを生成して開始。
     * スレッド生成と開始処理は {@code synchronized} により排他制御されるため、二重起動の競合を防ぐ。
     * </p>
     *
     * <p>
     * 生成されるスレッドは {@code Runnable}（このクラスの {@code run()} 実装）を実行し、名前は "GameThread" に設定。
     * </p>
     *
     * <h4>注意</h4>
     * <ul>
     *   <li>UI（Swing）の初期化が完了してから呼び出すこと（例: {@code windowOpened} イベント）。</li>
     *   <li>二重起動は内部で防止されるが、呼び出し側でも起動タイミングを管理するとより安全。</li>
     * </ul>
     *
     * @see #stopGame()
     */

    public synchronized void startGame() {
        if (gameThread == null || !gameThread.isAlive()) {
            gameThread = new Thread(this, "GameThread");
            gameThread.start();
        }
    }


    /**
     * ゲームループを実行しているスレッドを安全に停止します。
     * <p>
     * 実行フラグの更新、スレッドへの割り込み通知、および最大1秒間の終了待機（join）を
     * 順に行い、ゲームスレッドの安全かつ確実な停止を試みます。
     * 複数のスレッドからの同時呼び出しや二重停止を防ぐため、同期化（{@code synchronized}）されています。
     * </p>
     *
     * <p><strong>処理の流れ:</strong></p>
     * <ol>
     *   <li>{@code running} フラグを {@code false} に変更し、ゲームループへ終了要求を出します。</li>
     *   <li>{@code gameThread} の参照をローカル変数へ退避後、フィールドを {@code null} にクリアします。</li>
     *   <li>スレッドが存在する場合、{@link Thread#interrupt()} を呼び出してスリープやブロック状態を解除します。</li>
     *   <li>{@link Thread#join(long)} により、最大 1,000 ミリ秒間スレッドの完全終了を待機します。</li>
     *   <li>待機中に {@link InterruptedException} が発生した場合は、現在のスレッドの割り込みステータスを復元します。</li>
     * </ol>
     */

    public synchronized void stopGame() {
        running = false;
        Thread t = gameThread;
        gameThread = null;
        if (t != null) {
            t.interrupt();
            try {
                t.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // タイトル画面に移行せずそのままセーブした場所から開始できる
    public void retry() {

        if (unsavedNewGame) {
            System.out.println("DEBUG: retry from unsaved new game -> restartSafely()");
            restartSafely();
            if (environmentManager != null) {
                environmentManager.setUp();
            }
            setGameState(GameState.PLAY);
            getSoundmanager().playBGM("sound/Over_the_Cresting_Hill.wav");
            return;
        }

        // メニュー選択をスロット番号に変換
        int menuIndex = keyHandler.getCommandNum();

        // 優先順位: ユーザー選択（有効: 0..2） -> lastLoadedSlot（有効: 0..2） -> デフォルト（0)
        int slotToTry;
        if (lastLoadedSlot >= 0 && lastLoadedSlot <= 2) {
            slotToTry = lastLoadedSlot;
        } else if (initialLoadedSlot >= 0 && initialLoadedSlot <= 2) {
            slotToTry = initialLoadedSlot;
        } else {
            slotToTry = 0;
        }

        System.out.println("DEBUG: retry trying slot " + slotToTry + " (menuIndex=" + menuIndex + ", lastLoadedSlot=" + lastLoadedSlot + ")");

        // 実際にロードを試みる
        if (LoadManager.hasSaveData(slotToTry)) {
            Entity loadedPlayer = LoadManager.loadPlayer(slotToTry, this);
            if (loadedPlayer != null) {
                // 成功したら lastLoadedSlot を更新して状態を整える
                lastLoadedSlot = slotToTry;

                // ロードしたプレイヤーからマップID（論理ID）を取得する
                int targetMapId = loadedPlayer.getMapId();
                System.out.println("DEBUG retry branch: targetMapId=" + targetMapId
                        + ", STAIRS_DOWN_TILE_ID=" + STAIRS_DOWN_TILE_ID
                        + ", FOREST_TILE_ID=" + FOREST_TILE_ID
                        + ", MEADOW_TILE_ID=" + MEADOW_TILE_ID);

                // マップIDに応じて背景タイル（物理ID）を正しくロードし直す
                if (targetMapId == FOREST_TILE_ID) {
                    tileManager.loadMap(3);
                } else if (targetMapId == TileManager.HUT_TILE_ID) {
                    tileManager.loadMap(2);
                } else if (targetMapId == STAIRS_DOWN_TILE_ID) {
                    tileManager.loadMap(4);
                } else if (targetMapId == DESERT_TRANSITION_ID) {
                    tileManager.loadMap(5);
                } else {
                    tileManager.loadMap(MEADOW_TILE_ID);
                }
                currentMap = new map.GameMap(this);

                // マップやエンティティを再初期化（マップIDに応じて配置を分岐）
                if (currentMap != null) {
                    Entity[] objs = getObj();
                    if (objs != null) {
                        java.util.Arrays.fill(objs, null);
                    }
                    bossIntroPlayed = false;
                    currentMap.resetChickensState();
                    currentMap.removeAllChickens();

                    if (targetMapId == FOREST_TILE_ID) {
                        // --- ボスマップ用の配置 ---
                        assetSetter.setObjDoor("door_plant_primeval_25_36", "door_plant_primeval_25_36", 0, 3);
                        assetSetter.setObjKey("plant_primeval_key_25_42", "plant_primeval_key_25_42", 1, 3);
                        assetSetter.setObjPot("pot_7_37", "pot_12_42", 2, 3);
                        assetSetter.setObjChest("chest_1_44", "chest_6_44", 14, 3);
                        assetSetter.setBossMonGreenGoblin();
                    } else if (targetMapId == STAIRS_DOWN_TILE_ID) {
                        assetSetter.setObjStoneBlock("push_stone_block_38_1", "push_stone_block_48_10", 0, 4);
                        assetSetter.setBossMonCrabGuardian();
                    } else if (targetMapId == DESERT_TRANSITION_ID) {
                        assetSetter.setBossMonInfernoRock();
                    } else {
                        // --- 通常マップ（草原など）用の配置 ---
                        System.out.println("DEBUG retry -> normal map branch");
                        assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
                        assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
                        String oldManEventId = resolveOldManEventId();
                        assetSetter.setNpcOldMan(oldManEventId, 20, 20);
                        assetSetter.setNpcMalonyChicken("event_ev_1a13567146a_8251", 36, 13);
                        assetSetter.setMonster();
                        assetSetter.setInteractiveTile();
                        assetSetter.setObjLantern();
                    }
                }

                getKeyHandler().clearAllKeys();
                setPlayer((Player) loadedPlayer);
                setGameState(GameState.PLAY);
                player.setDeathSequenceStarted(false);
                player.setDead(false);
                player.setMoving(false);
                player.setInvincible(false);
                player.setState(Player.PlayerState.IDLE);

                if (player.getGameOverAnimator() != null) {
                    player.getGameOverAnimator().stop();
                }
                if (environmentManager != null) {
                    environmentManager.setUp();
                }

                getSoundmanager().playBGM("sound/Over_the_Cresting_Hill.wav");
                return;
            } else {
                System.out.println("DEBUG: LoadManager.loadPlayer returned null for slot " + slotToTry);
            }
        } else {
            System.out.println("DEBUG: no save data in slot " + slotToTry);
        }

        // セーブデータなし or ロード失敗 → 新規ゲーム
        restartSafely();

        setGameState(GameState.PLAY);
        getSoundmanager().playBGM("sound/Over_the_Cresting_Hill.wav");
        System.out.println("Starting a new game");
    }

    public void reloadFromSaveSlot(Player loadedPlayer, int slotNumber) {

        if (loadedPlayer == null) {
            return;
        }

        int savedX = loadedPlayer.getWorldX();
        int savedY = loadedPlayer.getWorldY();
        String savedDir = loadedPlayer.getDirection();
        int targetMapId = loadedPlayer.getMapId();

        lastLoadedSlot = slotNumber;
        if (initialLoadedSlot < 0) {
            initialLoadedSlot = slotNumber;
        }

        // 物理マップをロードし直す（retry() と同一）
        if (targetMapId == FOREST_TILE_ID) {
            tileManager.loadMap(3);
        } else if (targetMapId == TileManager.HUT_TILE_ID) {
            tileManager.loadMap(2);
        } else if (targetMapId == STAIRS_DOWN_TILE_ID) {
            tileManager.loadMap(4);
        } else if (targetMapId == DESERT_TRANSITION_ID) {
            tileManager.loadMap(5);
        } else {
            tileManager.loadMap(MEADOW_TILE_ID);
        }

        currentMap = new map.GameMap(this);

        // オブジェクト配列クリア＆マップ別再配置
        Entity[] objs = getObj();
        if (objs != null) {
            java.util.Arrays.fill(objs, null);
        }
        bossIntroPlayed = false;
        currentMap.resetChickensState();
        currentMap.removeAllChickens();

        if (targetMapId == FOREST_TILE_ID) {
            assetSetter.setObjDoor("door_plant_primeval_25_36", "door_plant_primeval_25_36", 0, 3);
            assetSetter.setObjKey("plant_primeval_key_25_42", "plant_primeval_key_25_42", 1, 3);
            assetSetter.setObjPot("pot_7_37", "pot_12_42", 2, 3);
            assetSetter.setObjChest("chest_1_44", "chest_6_44", 14, 3);
            assetSetter.setBossMonGreenGoblin();
        } else if (targetMapId == STAIRS_DOWN_TILE_ID) {
            assetSetter.setObjStoneBlock("push_stone_block_38_1", "push_stone_block_48_10", 0, 4);
            assetSetter.setBossMonCrabGuardian();
        } else if (targetMapId == DESERT_TRANSITION_ID) {
            assetSetter.setBossMonInfernoRock();
        } else {

            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            String oldManEventId = resolveOldManEventId();
            assetSetter.setNpcOldMan(oldManEventId, 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_1a13567146a_8251", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();
            assetSetter.setObjLantern();
            assetSetter.setObjRock();
        }

        // プレイヤー・入力・照明の復元（座標は必ず維持）
        if (getKeyHandler() != null) {
            getKeyHandler().clearAllKeys();
            getKeyHandler().setPlayerEnter(false);
        }
        setPlayer(loadedPlayer);
        loadedPlayer.setWorldX(savedX);
        loadedPlayer.setWorldY(savedY);
        if (savedDir != null) {
            loadedPlayer.setDirection(savedDir);
        }
        loadedPlayer.setDeathSequenceStarted(false);
        loadedPlayer.setDead(false);
        loadedPlayer.setMoving(false);
        loadedPlayer.setInvincible(false);
        loadedPlayer.setState(Player.PlayerState.IDLE);
        if (loadedPlayer.getGameOverAnimator() != null) {
            loadedPlayer.getGameOverAnimator().stop();
        }

        if (environmentManager != null) {
            environmentManager.setUp();
        }

        setGameState(GameState.PLAY);
        getSoundmanager().playBGM("sound/Over_the_Cresting_Hill.wav");
        repaint();
    }

    /**
     * ゲームを安全に再起動。
     *
     * <p>
     * このメソッドは次の順序で処理を行う：
     * </p>
     * <ol>
     *   <li>{@link #stopGame()} を呼んで現在のゲームループを安全に停止する。</li>
     *   <li>{@link #restart()} を呼んでゲーム状態（プレイヤー、マップ配置、アイテム等）を初期化する。</li>
     *   <li>{@link #startGame()} を呼んでゲームループを再起動する。</li>
     * </ol>
     *
     * <h4>設計上の注意</h4>
     * <ul>
     *   <li>{@code stopGame()} と {@code startGame()} は {@code synchronized} で保護されているため、
     *       再起動処理中の競合は基本的に防がれる。</li>
     *   <li>{@code stopGame()} は内部で {@code join(...)} を行う可能性があり、呼び出し元スレッドを一時的に待機させる。
     *       そのため Swing の EDT（UI スレッド）上で直接呼び出すと UI が固まる恐れがあります。UI ハンドラから呼ぶ場合は
     *       別スレッドで実行するか、非同期に処理する。</li>
     *   <li>ゲームスレッド自身からこのメソッドを呼ぶとデッドロックや自己待機が発生する可能性があるため避ける。</li>
     * </ul>
     *
     * <h4>用途</h4>
     * <p>
     * セーブデータのロード失敗後に新規ゲームを開始する場合や、ゲームオーバー後に完全に状態をリセットして再開したい場合などに使用する。
     * </p>
     *
     * @see #stopGame()
     * @see #restart()
     * @see #startGame()
     */

    public void restartSafely() {
        stopGame();    // ゲームループを止める
        restart();     // 状態初期化（プレイヤー等）
        startGame();   // 再起動
    }


    /**
     * ゲーム再スタート（ニューゲーム）時の初期化処理を行う。
     */

    public void restart() {

        unsavedNewGame = true;
        lastLoadedSlot = -1;
        initialLoadedSlot = -1;
        loadedPlayTimeSeconds = -1L;
        bossIntroPlayed = false;

        Player player = getPlayer();
        if (player != null) {
            player.setPlayTimeSeconds(0L);
            // 各ボスキー
            player.clearObtainedFragmentBossKeys();
            player.setDefaultValues();
            player.setDefaultPositions();
            player.restoreLifeAndMan();
            if (player.getInventory() != null) {
                player.getInventory().clear();
            }
            player.setItems();
            player.setCoin(500);
            // グリンフォースのかけらの枚数
            player.setGreenForceFragmentCount(0);
            player.setDeathSequenceStarted(false);
            player.setDead(false);
            player.setMoving(false);
            player.setInvincible(false);
            player.setState(Player.PlayerState.IDLE);
            if (player.getGameOverAnimator() != null) {
                player.getGameOverAnimator().stop();
            }
        }

        if (getKeyHandler() != null) {
            getKeyHandler().clearAllKeys();
            getKeyHandler().setPlayerEnter(false);
        }

        // 既存エンティティ・オブジェクト配列をフラッシュ
        Entity[] objs = getObj();
        if (objs != null) {
            java.util.Arrays.fill(objs, null);
        }

        // ニューゲームは常に開始マップ（MEADOW_TILE_ID）からスタート
        int startMapId = MEADOW_TILE_ID;
        if (player != null) {
            player.setMapId(startMapId);
        }

        tileManager.loadMap(startMapId);
        getSoundmanager().playBGM("sound/Over_the_Cresting_Hill.wav");

        currentMap = new map.GameMap(this);
        if (currentMap != null) {
            currentMap.resetChickensState();
            currentMap.removeAllChickens();

            // 開始マップ（MEADOW_TILE_ID）用の配置のみ
            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            String oldManEventId = resolveOldManEventId();
            assetSetter.setNpcOldMan(oldManEventId, 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_1a13567146a_8251", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();
            assetSetter.setObjLantern();
            assetSetter.setObjRock();
        }

        if (environmentManager != null) {
            environmentManager.setUp();
        }

        // ニューゲーム時にも既存の各スロット（0〜2）のメタデータをUIに読み込ませる
        for (int i = 0; i < 3; i++) {
            try {
                SaveMeta meta = SaveManager.loadMeta(i);
                if (meta != null) {
                    ui.setSaveMeta(i, meta);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * マップ遷移エフェクトを開始。
     *
     * @param newMapId 遷移先のマップID
     */

    public void startMapTransition(int newMapId) {
        this.pendingMapId = newMapId;
        this.onTransition = true;
        this.fadingOut = true;
        this.frameCount = 0;
        this.alpha = 0f;

        keyHandler.clearAllKeys();
        getPlayer().setMoving(false);
    }

    /**
     * ゲームループを実行。
     * FPS の管理を行い、定期的に更新および再描画を呼び出す。
     */

    @Override
    public void run() {
        running = true;
        long lastTime = System.nanoTime();
        // フレームの余り時間を数える
        double accumulator = 0.0;
        // FPS計測用タイマー（ナノ秒）
        long fpsTimer = 0L;
        // 1秒間のフレーム数カウント
        int framesThisSecond = 0;

        while (running && !Thread.currentThread().isInterrupted()) {
            long now = System.nanoTime();
            long elapsed = now - lastTime;
            lastTime = now;

            accumulator += elapsed / NANOS_PER_FRAME;
            if (accumulator > 10.0) accumulator = 10.0;

            while (accumulator >= 1.0) {
                safeUpdate();
                accumulator -= 1.0;
            }

            // 描画要求は「まだ要求していないときだけ」出す
            if (repaintPending.compareAndSet(false, true)) {
                // EDT に一度だけ描画を依頼する
                SwingUtilities.invokeLater(() -> {
                    try {
                        repaint();
                    } catch (RuntimeException e) {
                        safeRepaint();
                    } finally {
                        // EDT 側で描画要求が処理されたらフラグを戻す
                        repaintPending.set(false);
                    }
                });
            }

            // FPS カウント処理
            fpsTimer += elapsed;
            framesThisSecond++;

            if (fpsTimer >= NANOS_PER_SECOND) {
                logger.debug("Loop FPS: {}", framesThisSecond);
                framesThisSecond = 0;
                fpsTimer = 0;
            }

            updateFrameCounter();

            // FPS 計測
            // 精密なスリープ（次フレームまで待つ）
            long frameEnd = System.nanoTime();
            long frameElapsed = frameEnd - now;
            long sleepNanos = (long) NANOS_PER_FRAME - frameElapsed;
            if (sleepNanos > 0) {
                try {
                    Thread.sleep(Math.max(0, sleepNanos / 1_000_000L));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private void safeUpdate() {
        try {
            update(); // ゲームの状態更新（重い処理はここに入れない）
        } catch (RuntimeException e) {
            logger.error("Update error", e);
        }
    }

    private void safeRepaint() {
        try {
            repaint(); // 実際の描画は paintComponent で行う
        } catch (RuntimeException e) {
            logger.error("Repaint error", e);
        }
    }

    /**
     * フレームを作成して表示します（Window インタフェースの実装）。
     *
     * <p>
     * このメソッドはフレームの遅延初期化を行い、以下の責務を持つ：
     * </p>
     * <ul>
     *   <li>FrameFactory を使って {@code GameFrame} を生成し、実際の {@link javax.swing.JFrame} を取得する。</li>
     *   <li>ウィンドウリスナを登録し、ウィンドウが開いたときに {@link #startGame()} を呼んでゲームループを開始する。</li>
     *   <li>ウィンドウが閉じられたときは別スレッド（"ShutdownWorker"）で {@link #stopGame()} を呼び、ゲームループの安全な停止を待った後に
     *       {@link javax.swing.SwingUtilities#invokeLater(Runnable)} を使って EDT 上で {@code JFrame#dispose()} を実行する。</li>
     * </ul>
     *
     * <h4>設計上の注意</h4>
     * <ul>
     *   <li>フィールド初期化時に {@code this} を外部に渡さない（遅延初期化）ことで、未初期化状態で別スレッドに参照されるリスクを避ける。</li>
     *   <li>{@code startGame()} は UI の初期化が完了したタイミング（{@code windowOpened}）で呼ぶことで、ゲームスレッドが未初期化のフィールドを参照することを防ぐ。</li>
     *   <li>{@code stopGame()} は内部で {@code join()} を行う可能性があるため、EDT をブロックしないよう必ず別スレッドから呼び出す。</li>
     *   <li>ウィンドウ破棄（dispose）は必ず EDT 上で行うこと（Swing のスレッドルールに従う）。</li>
     * </ul>
     *
     * <h4>副作用と例外</h4>
     * <ul>
     *   <li>FrameFactory の実装が期待する型（{@code GameFrame} が正しく {@code JFrame} を返す）であることを前提とする。</li>
     *   <li>フレーム生成や表示に失敗した場合は呼び出し側で適切にログや例外処理を行うこと。</li>
     * </ul>
     */

    @Override
    public void frame() {
        // フィールドは遅延初期化しておく（コンストラクタで this を渡さない）
        GameFrame gf = FrameFactory.createFrame(baseDisplay(), this);
        JFrame jf = gf.create();

        jf.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                startGame();
            }

            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                new Thread(() -> {
                    stopGame();
                    javax.swing.SwingUtilities.invokeLater(jf::dispose);
                }, "ShutdownWorker").start();
            }
        });
    }


    /**
     * フェードアウト／フェードインを含むマップ遷移エフェクトを更新。
     * フェードアウト完了時に map を切り替え、その後フェードインを行う。
     */

    private void updateTransition() {

        frameCount++;

        if (fadingOut) {
            alpha = frameCount / (float) TRANSITION_DURATION;

            if (frameCount >= TRANSITION_DURATION) {
                changeMap(pendingMapId);
                fadingOut = false;
                frameCount = 0;
            }
        } else {
            alpha = 1f - frameCount / (float) TRANSITION_DURATION;

            if (frameCount >= TRANSITION_DURATION) {
                alpha = 0f;
                onTransition = false;
                frameCount = 0;
            }
        }
    }

    /**
     * 毎フレーム呼び出され、ゲームの各エンティティやオブジェクトの状態を更新。
     * playState 時にはプレイヤー、NPC、モンスター、アイテム、発射物、パーティクル、タイル等を順次更新し、
     * pauseState 時には何も処理を行わない。
     */

    public void update() {

        long nowNano = System.nanoTime();
        double deltaSeconds = (nowNano - lastUpdateTimeNano) / 1_000_000_000.0;
        if (deltaSeconds < 0) deltaSeconds = 0;
        if (deltaSeconds > 1.0) deltaSeconds = 1.0;
        lastUpdateTimeNano = nowNano;

        // ポーズ中は遷移・プレイ時間ともに止める
        if (gameState == GameState.PAUSE) {
            return;
        }

        // プレイ時間更新（1秒刻みで増える）
        if (player != null) {
            player.updatePlayTime(deltaSeconds);
        }


        if (gameState == GameState.PLAY) {

            // フェードアウト／フェードインの進行（PLAY以外へ切り替わっても止めない）
            if (eventHandler != null) {
                eventHandler.updateTransition();
                if (eventHandler.isOnTransition()) {
                    updateTransition();
                    return;
                }
            }
            if (onTransition) {
                updateTransition();
                return;
            }

            if (currentMapIndex == GREEN_GOBLIN_BOSS_TILE && !bossIntroPlayed) {
                checkBossRoomTrigger();
            }

            if (currentMapIndex == CRAB_GUARDIAN_BOSS_TILE && !bossIntroPlayed) {
                checkBossRoomTrigger();
            }

            if (currentMapIndex == INFERNO_ROCK_BOSS_TILE && !bossIntroPlayed) {
                checkBossRoomTrigger();
            }

            System.out.println("currentMapIndex =" + currentMapIndex);

            environmentManager.update(deltaSeconds);

            if (tileManager != null) {
                tileManager.update(deltaSeconds);
            }

            if (tileManager.getWaterEffectManager() != null) {
                tileManager.getWaterEffectManager().update(deltaSeconds);
            }

            player.update();

            for (Entity entity : npc) {
                if (entity != null) {
                    if (entity.getMapId() != currentMapIndex) continue;
                    entity.update();
                }
            }
            for (int i = 0; i < monster.length; i++) {
                Entity e = monster[i];
                if (e == null) continue;

                // 更新は生存中のみ
                if (e.getAlive()) {
                    e.update();
                }

                // ワールド上に存在すべきでないなら配列から除去
                if (!e.getAlive()) {
                    if (e instanceof MonGreenGoblin || e instanceof MonCrabGuardian
                            || e instanceof MonInfernoRock) {
                        System.out.println("BOSS! Stopping boss BGM.");
                        getSoundmanager().stopBGM();
                    }
                    monster[i] = null;
                }
            }

            for (int i = 0; i < itemList.size(); i++) {
                Entity item = itemList.get(i);
                if (item == null) continue;

                if (item.getAlive() && collisionChecker.checkPlayer(item)) {
                    if (item instanceof ObjVertBronze) {
                        player.addCoin(((ObjVertBronze) item));
                    } else if (item instanceof ObjVertGreen coin) {
                        player.addCoin(coin);
                    } else if (item instanceof ObjVertBlue coin) {
                        player.addCoin(coin);
                    } else if (item instanceof ObjVertRed coin) {
                        player.addCoin(coin);
                    } else if (item instanceof ObjVertSilver coin) {
                        player.addCoin(coin);
                    } else if (item instanceof ObjVertGold coin) {
                        player.addCoin(coin);
                    } else if (item instanceof ObjRedPotion) {
                        player.healRedPotion((ObjRedPotion) item);
                    } else if (item instanceof ObjGreenPotion) {
                        player.healGreenPotion((ObjGreenPotion) item);
                    } else if (item instanceof ObjGreenForceFragment) {
                        player.addGreenForceFragment();
                    }
                    item.setAlive(false);
                }

                if (!item.getAlive()) {
                    itemList.remove(i--);
                }
            }
            for (int i = 0; i < projectileList.size(); i++) {
                if (projectileList.get(i) != null) {
                    if (projectileList.get(i).getAlive()) {
                        projectileList.get(i).update();
                    }
                    if (!projectileList.get(i).getAlive()) {
                        projectileList.remove(i--);
                    }
                }
            }
            for (int i = 0; i < particleList.size(); i++) {
                if (particleList.get(i) != null) {
                    if (particleList.get(i).getAlive()) {
                        particleList.get(i).update();
                    }
                    if (!particleList.get(i).getAlive()) {
                        particleList.remove(i--);
                    }
                }
            }
            for (int i = 0; i < iTile.length; i++) {
                if (iTile[i] != null) {
                    iTile[i].update();
                }
            }
            for (int i = 0; i < obj.length; i++) {
                if (obj[i] != null) {
                    obj[i].update();
                }
            }
            ui.getDamagePopupManager().updateAll();
            ui.updateGameOver(deltaSeconds);

        } else if (gameState == GameState.SLEEP) {
            if (ui.getSleepCtx() != null) {
                ui.getSleepCtx().update(deltaSeconds);
            }
        }

        if (gameState == GameState.BOSS_CUTSCENE) {
            if (ui != null) {
                ui.updateBossCutscene(deltaSeconds);
            }
        }

        if (gameState == GameState.GAME_OVER) {
            player.setDeltaSeconds(deltaSeconds);
            player.update(); // 死亡アニメ更新のため
            ui.updateGameOver(deltaSeconds);
        }

        if (gameState == GameState.PAUSE) {

        }
    }

    // ボス部屋侵入判定
    private void checkBossRoomTrigger() {

        int tileSize = FrameApp.getTileSize();
        int playerTileX = player.getWorldX() / tileSize;
        int playerTileY = player.getWorldY() / tileSize;

        TileManager tm = getTileManager();
        if (tm == null) return;
        if (bossIntroPlayed) {
            setBossIntroPlayed(false);
        }

        int[][] mapTileNum = tm.getMapTileNum();
        if (playerTileX < 0 || playerTileX >= mapTileNum.length ||
                playerTileY < 0 || playerTileY >= mapTileNum[0].length) {
            return;
        }

        // グリーンゴブリン ボス演出
        if (!bossIntroPlayed && isGreenGoblinTrigger(playerTileX, playerTileY)) {
            MonGreenGoblin goblin = findBossInMonsters(MonGreenGoblin.class);
            if (goblin != null) {
                startBossIntro(goblin, "sound/Beneath_the_Moss_Covered_Throne.wav");
                bossIntroPlayed = true;
                if (ui != null) {
                    ui.startBossCutscene(goblin);
                }
            }
            return;
        }

        // クラブガーディアン ボス演出
        if (!bossIntroPlayed && isCrabGuardianTrigger(playerTileX, playerTileY)) {
            MonCrabGuardian crab = findBossInMonsters(MonCrabGuardian.class);
            if (crab != null) {
                startBossIntro(crab, "sound/Beneath_the_Moss_Covered_Throne.wav");
                bossIntroPlayed = true;
                if (ui != null) {
                    ui.startBossCutscene(crab);
                }
            }
            return;
        }

        // インフェルノロック ボス演出
        if (!bossIntroPlayed && isInfernoRockTrigger(playerTileX, playerTileY)) {
            MonInfernoRock infernoRock = findBossInMonsters(MonInfernoRock.class);
            if (infernoRock != null) {
                startBossIntro(infernoRock, "sound/Beneath_the_Moss_Covered_Throne.wav");
                bossIntroPlayed = true;
                if (ui != null) {
                    ui.startBossCutscene(infernoRock);
                }
            }
        }
    }

    /**
     * マップを新しい ID のマップへ切り替える。
     * 古いマップのエンティティやオブジェクトをクリアした上で新規ロードし、
     * プレイヤー位置や NPC/モンスター配置を初期化。
     *
     * @param newMap 切り替え先のマップID
     */

    public void changeMap(int newMap) {

        int tileSize = FrameApp.getTileSize();
        currentMapIndex = newMap;

        changeBGM(currentMapIndex);

        if (currentMapIndex == TileManager.HUT_TILE_ID) {

            clearSceneState();
            tileManager.loadMap(2);
            startMapTransition(2);
            getPlayer().setWorldX(tileSize * 25);
            getPlayer().setWorldY(tileSize * 13);
            assetSetter.setNpcMerChant("ev_19f0c26ecd8_a4d0", 29, 11);
            assetSetter.setNpcSave("ev_19f0c26d9f2_a82a", 27, 11);
            assetSetter.setNpcInnkeeper("event_ev_1a11ff70f58_2a6a", 25, 11);

            repaint();

        } else if (currentMapIndex == MEADOW_TILE_ID) {

            clearSceneState();
            tileManager.loadMap(MEADOW_TILE_ID);
            startMapTransition(1);
            getPlayer().setWorldX(tileSize * 23);
            getPlayer().setWorldY(tileSize * 4);

            assetSetter.setNpcOldMan("ev_19f0d3eff03_e5c1", 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_19f74d4dd02_4941", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();
            assetSetter.setObjAxe();
            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            assetSetter.setObjRock();
            assetSetter.setObjLantern();

            repaint();

        } else if (currentMapIndex == FOREST_TILE_ID) {

            bossIntroPlayed = false;
            clearSceneState();
            tileManager.loadMap(3);
            startMapTransition(3);
            getPlayer().setWorldX(tileSize * 2);
            getPlayer().setWorldY(tileSize * 48);
            getPlayer().setDirection("right");

            assetSetter.setObjDoor("door_plant_primeval_25_36", "door_plant_primeval_25_36", 0, 3);
            assetSetter.setObjKey("plant_primeval_key_25_42", "plant_primeval_key_25_42", 1, 3);

            assetSetter.setObjPot("pot_7_37", "pot_12_42", 2, 3);
            assetSetter.setObjChest("chest_1_44", "chest_6_44", 24, 3);

            assetSetter.setBossMonGreenGoblin();

            repaint();

        } else if (currentMapIndex == STAIRS_DOWN_TILE_ID) {

            bossIntroPlayed = false;
            clearSceneState();
            tileManager.loadMap(4);
            startMapTransition(4);
            getPlayer().setWorldX(tileSize * 48);
            getPlayer().setWorldY(tileSize * 2);
            getPlayer().setDirection("down");

            assetSetter.setObjStoneBlock("push_stone_block_38_1", "push_stone_block_48_10", 0, 4);

            assetSetter.setBossMonCrabGuardian();

            repaint();

        } else if (currentMapIndex == STAIRS_UP_TILE_ID) {

            clearSceneState();
            tileManager.loadMap(MEADOW_TILE_ID);
            startMapTransition(2);
            getPlayer().setWorldX(tileSize * 10);
            getPlayer().setWorldY(tileSize * 9);
            getPlayer().setDirection("down");

            assetSetter.setNpcOldMan("ev_19f0d3eff03_e5c1", 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_19f74d4dd02_4941", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();
            assetSetter.setObjAxe();
            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            assetSetter.setObjRock();
            assetSetter.setObjLantern();

            repaint();

        } else if (currentMapIndex == TileManager.FOREST_TRANSITION_ID) {

            clearSceneState();
            tileManager.loadMap(MEADOW_TILE_ID);
            startMapTransition(2);
            getPlayer().setWorldX(tileSize * 31);
            getPlayer().setWorldY(tileSize * 4);
            getPlayer().setDirection("down");

            assetSetter.setNpcOldMan("ev_19f0d3eff03_e5c1", 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_19f74d4dd02_4941", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();
            assetSetter.setObjAxe();
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjRock();
            assetSetter.setObjLantern();

            repaint();

        } else if (currentMapIndex == DESERT_TRANSITION_ID) {

            bossIntroPlayed = false;
            clearSceneState();
            tileManager.loadMap(5);
            startMapTransition(5);
            getPlayer().setWorldX(tileSize * 25);
            getPlayer().setWorldY(tileSize * 2);
            getPlayer().setDirection("down");

            assetSetter.setBossMonInfernoRock();

            repaint();

        } else if (currentMapIndex == DESERT_ENTRANCE_ID) {

            System.out.println("mapId=" + currentMapIndex);
            clearSceneState();
            changeBGM(MEADOW_TILE_ID);
            tileManager.loadMap(MEADOW_TILE_ID);
            startMapTransition(2);
            getPlayer().setWorldX(tileSize * 24);
            getPlayer().setWorldY(tileSize * 47);
            getPlayer().setDirection("up");

            assetSetter.setNpcOldMan("ev_19f0d3eff03_e5c1", 20, 20);
            assetSetter.setNpcMalonyChicken("event_ev_19f74d4dd02_4941", 36, 13);
            assetSetter.setMonster();
            assetSetter.setInteractiveTile();
            assetSetter.setObjAxe();
            assetSetter.setObjPot("pot_25_15", "pot_27_16", 0, MEADOW_TILE_ID);
            assetSetter.setObjChest("chest_25_19", "chest_35_19", 9, MEADOW_TILE_ID);
            assetSetter.setObjRock();
            assetSetter.setObjLantern();

            repaint();
        }

        if (getEventHandler() != null) {
            getEventHandler().setCanTouchEvent(true);
            getEventHandler().setPreviousEventX(getPlayer().getWorldX());
            getEventHandler().setPreviousEventY(getPlayer().getWorldY());
        }
    }

    /**
     * ゲーム画面および UI、デバッグテキストの描画を行う。
     * フェード中は黒のオーバーレイを適用し、タイトル画面とワールド描画を切り替える。
     *
     * @param g 描画に使用する Graphics オブジェクト
     * @throws IllegalArgumentException g が null の場合
     */

    @Override
    public void paintComponent(Graphics g) {

        long drawStart = System.nanoTime();

        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;

        int viewX = player.getWorldX() - player.getScreenX();
        int viewY = player.getWorldY() - player.getScreenY();

        if (gameState == GameState.TITLE || gameState == GameState.LOAD
                || gameState == GameState.OPTION) {
            getUi().draw(g2);
        } else {

            // シェイクのオフセットを計算して画面全体に適用
            int shakeX = (ui != null) ? ui.getShakeOffsetX() : 0;
            int shakeY = (ui != null) ? ui.getShakeOffsetY() : 0;
            g2.translate(shakeX, shakeY);

            if (onTransition) {
                Composite old = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, Math.min(1f, Math.max(0f, alpha))
                ));
                g2.setColor(Color.black);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setComposite(old);
            }
            // フェードアウト中は前のマップ
            if (!onTransition || !fadingOut) {
                // 通常のワールド描画
                tileManager.draw(g2);
                if (tileManager.getWaterEffectManager() != null) {
                    tileManager.getWaterEffectManager().draw(g2, viewX, viewY);
                }
                renderEntitiesAndObjects(g2);
                environmentManager.draw(g2);
                ui.draw(g2);
            }

            // 遷移中は常に黒オーバーレイを描画
            if (onTransition) {
                Composite old = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, alpha
                ));
                g2.setColor(Color.BLACK);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setComposite(old);
            }

            // シェイクを元に戻す（UIの黒帯やデバッグ文字を揺らさないため）
            g2.translate(-shakeX, -shakeY);

            // グニャグニャ歪み＋フェードアウト／フェードインのオーバーレイ
            if (eventHandler != null) {
                eventHandler.drawTransitionOverlay(g2);
            }

            // ボス演出用のUI（黒帯や文字カットイン）を一番上に描画
            if (gameState == GameState.BOSS_CUTSCENE && ui != null) {
                ui.drawBossCutscene(g2);
            }

            if (keyHandler.isShowDebugText() && gameState == GameState.PLAY) {

                int tileSize = FrameApp.getTileSize();
                long drawEnd = System.nanoTime();
                long passed = drawEnd - drawStart;

                g2.setFont(new Font("アリアル", Font.PLAIN, 20));
                g2.setColor(Color.WHITE);

                int debugX = 10;
                int debugY = 400;
                int lineHeight = 20;
                double nanosecond = 1000000000.0;

                g2.drawString("描画時間: " + passed / nanosecond + "秒", debugX, debugY);
                debugY += lineHeight;

//                g2.drawString("WorldX: " + player.getWorldX(), debugX, debugY);
//                debugY += lineHeight;
//                g2.drawString("WorldY: " + player.getWorldY(), debugX, debugY);
//                debugY += lineHeight;
//
//                int row = player.getWorldX() / tileSize;
//                int col = player.getWorldY() / tileSize;

                // 既存の Row/Col 表示の下に追加
//                g2.drawString("LastSafe=(" + player.lastSafeWorldX + "," + player.lastSafeWorldY + ") frame=" + player.lastSafeFrame, debugX, debugY);
//                debugY += lineHeight;

                Rectangle sa = player.getSolidArea();
                g2.drawString("SA off=(" + player.getSolidAreaDefaultX() + "," + player.getSolidAreaDefaultY() + ") size=(" + sa.width + "," + sa.height + ")", debugX, debugY);
                debugY += lineHeight;

                int tileX = (player.getWorldX() + player.getSolidAreaDefaultX()) / tileSize;
                int tileY = (player.getWorldY() + player.getSolidAreaDefaultY()) / tileSize;
                g2.drawString("TileX=" + tileX + " TileY=" + tileY + " tileSize=" + tileSize, debugX, debugY);
                debugY += lineHeight;

                // 追加表示（既存の debugY の下に挿入）
                int probe = Math.max(1, player.getSpeed());
                g2.drawString("Probe=" + probe + " isCollision=" + player.isCollision(), debugX, debugY);
                debugY += lineHeight;
                g2.drawString("saWorld=(" + (player.getWorldX() + sa.x) + "," + (player.getWorldY() + sa.y) + ") saDefault=("
                        + player.getSolidAreaDefaultX() + "," + player.getSolidAreaDefaultY() + ")", debugX, debugY);
                debugY += lineHeight;
                g2.drawString("LastSnap=" + player.lastSnapTimeMs + " SnapThr=" + Player.SNAP_PENETRATION_THRESHOLD, debugX, debugY);
                debugY += lineHeight;

                // タイルID と当該タイルの collision フラグを表示
                TileManager tm = getTileManager();
                int[][] map = tm.getMapTileNum();
                int mapCols = player.getMapCols();
                int mapRows = player.getMapRows();
                int col = tileX, row = tileY;
                int tileId = -1;
                try {
                    tileId = map[col][row];
                } catch (Throwable ignored) {
                }
                String tileInfo = "Tile(" + col + "," + row + ") id=" + tileId;
                try {
                    Tile t = tm.getTiles()[tileId];
                    tileInfo += " coll=" + (t.collision || t.bombCollision || t.potCollision);
                } catch (Throwable ignored) {
                }
                g2.drawString(tileInfo, debugX, debugY);
                debugY += lineHeight;

            }
        }
    }

    /**
     * レンダリング対象のエンティティおよびオブジェクトを描画。
     *
     * @param g2 描画に使用する Graphics2D オブジェクト
     * @throws IllegalArgumentException g2 が null の場合
     */

    private void renderEntitiesAndObjects(Graphics2D g2) {

        for (int i = 0; i < iTile.length; i++) {
            if (iTile[i] != null) {
                iTile[i].draw(g2);
            }
        }

        for (int i = 0; i < obj.length; i++) {
            if (obj[i] != null) {
                obj[i].draw(g2);
            }
        }

        for (Entity item : itemList) {
            if (item != null && item.getAlive()) {
                item.draw(g2);
            }
        }

        for (Entity paList : particleList) {
            if (paList != null) {
                paList.draw(g2);
            }
        }

        // 各リストを描画前にスナップショット（コピー）してから回す
        List<Entity> projectileSnapshot = new ArrayList<>(projectileList);

        List<Entity> entityList = new ArrayList<>();

        if (player != null) {
            entityList.add(player);
        }

        for (Entity entity : npc) {
            if (entity != null) {
                entityList.add(entity);
            }
        }
        for (Entity entity : monster) {
            if (entity != null) {
                entityList.add(entity);
            }
        }
        for (Entity proList : projectileSnapshot) {
            if (proList != null && proList.getAlive()) {
                entityList.add(proList);
            }
        }

        entityList.sort(Comparator.comparingInt(Entity::getWorldY));

        for (Entity entity : entityList) {
            entity.draw(g2);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
        }
        entityList.clear();
    }

    /**
     * 現在のプレイヤーインスタンスを返す。
     *
     * @return Player オブジェクト
     */

    public Player getPlayer() {
        return player;
    }

    /**
     * 現在の KeyHandler インスタンスを返す。
     *
     * @return KeyHandler オブジェクト
     */

    public KeyHandler getKeyHandler() {
        return keyHandler;
    }

    /**
     * 現在の TileManager インスタンスを返す。
     *
     * @return TileManager オブジェクト
     */

    public TileManager getTileManager() {
        return tileManager;
    }

    /**
     * 現在の CollisionChecker インスタンスを返す。
     *
     * @return CollisionChecker オブジェクト
     */

    public CollisionChecker getCollisionChecker() {
        return collisionChecker;
    }

    /**
     * 現在のゲームステートを取得する。
     *
     * @return 現在の gameState 値
     */

    public synchronized GameState getGameState() {
        return gameState;
    }

    public synchronized void setGameState(GameState newState) {
        if (newState == null) throw new IllegalArgumentException("gameState must not be null");
        this.gameState = newState;

        if (newState == GameState.GAME_OVER) {
            if (soundManager != null) {
                soundManager.stopBGM();
            }
        }
    }

    public synchronized Language getLanguage() {
        return currentLanguage;
    }

    public synchronized void setLanguage(Language lang) {
        if (lang != null) {
            currentLanguage = lang;
        }
    }

    /**
     * 現在配置されている NPC 配列を返す。
     *
     * @return Entity 型の配列（npc）
     */

    public Entity[] getNPC() {
        return npc;
    }

    /**
     * 現在配置されているモンスター配列を返す。
     *
     * @return Entity 型の配列（monster）
     */

    public Entity[] getMonster() {
        return monster;
    }

    /**
     * NPC 配列を新しいものに置き換える。
     *
     * @param npc 新しい Entity 配列
     * @throws IllegalArgumentException npc が null の場合
     */

    public void setNPC(Entity[] npc) {
        this.npc = npc;
    }

    /**
     * モンスター配列を新しいものに置き換える。
     *
     * @param monster 新しい Entity 配列
     * @throws IllegalArgumentException monster が null の場合
     */

    public void setMonster(Entity[] monster) {
        this.monster = monster;
    }

    /**
     * UI 管理オブジェクトを返す。
     *
     * @return UI オブジェクト
     */

    public UI getUi() {
        return ui;
    }

    /**
     * サウンド管理オブジェクトを返す。
     *
     * @return SoundManager オブジェクト
     */

    public SoundManager getSoundmanager() {
        return soundManager;
    }

    /**
     * AssetSetter 管理オブジェクトを返す。
     *
     * @return AssetSetter オブジェクト
     */

    public AssetSetter getAssetSetter() {
        return assetSetter;
    }

    /**
     * 現在の Projectile リストを返す。
     *
     * @return ArrayList&lt;Projectile&gt; オブジェクト
     */

    public ArrayList<Projectile> getProjectileList() {
        return projectileList;
    }

    /**
     * 現在のパーティクルリストを返す。
     *
     * @return ArrayList&lt;Entity&gt; オブジェクト
     */

    public ArrayList<Entity> getParticleList() {
        return particleList;
    }

    /**
     * 現在のインタラクティブタイル配列を返す。
     *
     * @return InteractiveTile[] オブジェクト
     */

    public InteractiveTile[] getItile() {
        return iTile;
    }

    /**
     * インタラクティブタイル配列を置き換える。
     *
     * @param iTile 新しい InteractiveTile 配列
     * @throws IllegalArgumentException iTile が null の場合
     */

    public void setItile(InteractiveTile[] iTile) {
        this.iTile = iTile;
    }

    /**
     * 現在のオブジェクト配列を返す。
     *
     * @return Entity[] オブジェクト
     */

    public Entity[] getObj() {
        return obj;
    }

    public void setObj(Entity[] obj) {
        this.obj = obj;
    }

    /**
     * ダイアログアクティブ状態を設定する。
     *
     * @param active 新しいダイアログアクティブ状態
     * @return void
     */

    public void setDialogueActive(boolean active) {
        this.dialogueActive = active;
    }

    /**
     * アイテムをドロップし、ワールド座標をソースと同じ位置に設定する。
     *
     * @param droppedItem ドロップするアイテム Entity
     * @param source      ドロップ元となる Entity
     * @throws IllegalArgumentException droppedItem または source が null の場合
     */

    public void dropItem(Entity droppedItem, Entity source) {
        System.out.println("【dropItem】呼ばれた／itemList before=" + itemList.size());
        droppedItem.setWorldX(source.getWorldX());
        droppedItem.setWorldY(source.getWorldY());
        droppedItem.setAlive(true);
        itemList.add(droppedItem);
        System.out.println("【dropItem】 今の itemList サイズ=" + itemList.size());
    }

    /**
     * 指定された NPC インデックスのルート追従を開始する。
     *
     * @param npcIndex NPC 配列内のインデックス
     * @param mapId    ルート追従を行うマップID
     * @param pathId   ルートID
     * @throws IndexOutOfBoundsException npcIndex が範囲外の場合
     */

    public void startNpcRoute(int npcIndex, int mapId, int pathId) {
        if (npcIndex < 0 || npcIndex >= npc.length) return;
        Entity e = npc[npcIndex];
        if (e instanceof NpcOldMan oldMan) {
            oldMan.startRouteFollow(mapId, pathId);
        }
    }

    /**
     * デバッグ用にヒットボックス表示のトグルを行う。
     */

    public void toggleHitBoxDebug() {
        showHitBoxes = !showHitBoxes;
    }

    /**
     * マップ遷移中かどうかを返す。
     *
     * @return onTransition（boolean）
     */

    public boolean isOnTransition() {
        return onTransition;
    }

    /**
     * プレイヤーを設定
     *
     * @param player 設定するプレイヤーオブジェクト
     */

    public void setPlayer(Player player) {
        this.player = player;
    }

    /**
     * イベントハンドラを取得
     *
     * @return 現在登録されている EventHandler インスタンス
     */

    public EventHandler getEventHandler() {
        return eventHandler;
    }

    /**
     * 指定したマップ ID に対応する BGM のキーまたはパスを取得
     *
     * @param mapId BGM を取得したいマップの識別子
     * @return マップに対応する BGM のキーまたはパス。存在しない場合は null を返す
     */

    private String getBgmForMap(int mapId) {
        return mapBgmMap.get(mapId);
    }

    /**
     * 読み込まれたプレイ時間を秒単位で取得
     *
     * @return 読み込まれたプレイ時間（秒）
     */

    public long getLoadedPlayTimeSeconds() {
        return loadedPlayTimeSeconds;
    }

    /**
     * 読み込まれたプレイ時間を秒単位で設定
     *
     * @param seconds 設定するプレイ時間（秒）
     */

    public void setLoadedPlayTimeSeconds(long seconds) {
        this.loadedPlayTimeSeconds = seconds;
    }

    /**
     * 現在のマップを取得
     *
     * @return 現在表示または操作対象となっている GameMap インスタンス
     */

    public map.GameMap getCurrentMap() {
        return currentMap;
    }

    /**
     * オブジェクト配列にエンティティを追加
     * 空きスロットが見つかれば追加して true を返す
     *
     * @param e 追加するエンティティ
     * @return 追加に成功した場合は true、空きがなければ false
     */

    public boolean addObject(Entity e) {
        for (int i = 0; i < obj.length; i++) {
            if (obj[i] == null) {
                obj[i] = e;
                return true;
            }
        }
        return false;
    }

    /**
     * マップ上の全モンスター参照をクリア
     * 配列内の参照をすべて null に設定
     */

    public void clearMonsters() {
        for (int i = 0; i < monster.length; i++) monster[i] = null;
    }

    public int indexOfObj(Entity e) {
        Entity[] objs = getObj();
        if (objs == null) return -1;
        for (int i = 0; i < objs.length; i++) {
            if (objs[i] == e) return i;
        }
        return -1;
    }

    public int indexOfMonster(Entity e) {
        Entity[] monsters = getMonster();
        if (monsters == null) return -1;
        for (int i = 0; i < monsters.length; i++) {
            if (monsters[i] == e) return i;
        }
        return -1;
    }

    public boolean removeMonster(Entity target) {
        if (target == null || this.monster == null) return false;
        for (int i = 0; i < this.monster.length; i++) {
            if (this.monster[i] == target) {
                this.monster[i] = null;
                System.out.println("[DBG] removeMonster removed idx=" + i + " id=" + System.identityHashCode(target));
                return true;
            }
        }
        return false;
    }

    /**
     * シーン上のすべてのエンティティ、ドロップアイテム、エフェクト、キー入力を一括クリアします。
     */

    private void clearSceneState() {
        Arrays.fill(npc, null);
        Arrays.fill(monster, null);
        Arrays.fill(obj, null);
        Arrays.fill(iTile, null);

        if (itemList != null) itemList.clear();
        if (projectileList != null) projectileList.clear();
        if (particleList != null) particleList.clear();

        getKeyHandler().clearAllKeys();
    }

    /**
     * BGMを非同期でフェードアウトし、指定時間後に新曲を再生します（Thread.sleep回避）。
     */

    public void changeBGM(int mapIndex) {
        String newBgm = getBgmForMap(mapIndex);
        if (newBgm == null || newBgm.equals(getSoundmanager().getCurrentBgmName())) {
            return;
        }

        getSoundmanager().fadeOutBGM(500);

        // スレッドを停止させずに 520ms 後に新BGMを開始
        Executors.newSingleThreadScheduledExecutor().schedule(() -> {
            getSoundmanager().playBGM(newBgm);
        }, 520, TimeUnit.MILLISECONDS);
    }

    private void startBossIntro(Entity boss, String bgmPath) {
        System.out.println("Boss trigger activated! Starting boss intro cutscene for: " + boss.getName());
        gameState = GameState.BOSS_CUTSCENE;
        if (getSoundmanager() != null && bgmPath != null) {
            getSoundmanager().playBGM(bgmPath);
        }
    }

    private <T extends Entity> T findBossInMonsters(Class<T> bossClass) {
        if (monster == null) return null;
        for (Entity e : monster) {
            if (bossClass.isInstance(e)) {
                return bossClass.cast(e);
            }
        }
        return null;
    }

    private boolean isGreenGoblinTrigger(int playerTileX, int playerTileY) {
        return player.getMapId() == GREEN_GOBLIN_BOSS_TILE && playerTileX == 25 && playerTileY == 22;
    }

    private boolean isCrabGuardianTrigger(int playerTileX, int playerTileY) {
        return player.getMapId() == CRAB_GUARDIAN_BOSS_TILE && playerTileX == 29 && playerTileY == 15;
    }

    private boolean isInfernoRockTrigger(int playerTileX, int playerTileY) {
        return player.getMapId() == INFERNO_ROCK_BOSS_TILE && playerTileX == 25 && playerTileY == 10;
    }

    // ニューゲームからセーブ成功時
    public void markSaveCompleted(int slotNumber) {
        this.unsavedNewGame = false;
        this.lastLoadedSlot = slotNumber;
    }

    /**
     * DB の MapModel インスタンスを取得
     *
     * @return DB から読み込まれた MapModel インスタンス。未設定の場合は null を返す
     */

    public MapModel getModel() {
        return model;
    }

    // メインループの1フレームごとに呼ぶ
    public void updateFrameCounter() {
        frameCounter++;
        if (frameCounter == Integer.MAX_VALUE) frameCounter = 0; // オーバーフロー対策
    }

    public int getFrameCounter() {
        return frameCounter;
    }

    public int getCurrentMapIndex() {
        return currentMapIndex;
    }

    public EntityFactory getEntityFactory() {
        return entityFactory;
    }

    public LanguageManager getLanguageManager() {
        return languageManager;
    }

    public boolean setBossIntroPlayed(boolean bossIntroPlayed) {
        return this.bossIntroPlayed = bossIntroPlayed;
    }
}