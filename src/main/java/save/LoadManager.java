package save;

import db.DbManager;
import entity.*;
import entity.type.*;
import factory.EntityFactory;
import object.ObjAura;
import player.Player;
import window.GameWindow;

import java.sql.*;
import java.util.List;

public class LoadManager {

    private static final int FLAG_GREEN_GOBLIN = 1;
    private static final int FLAG_CRAB_GUARDIAN = 2;
    private static final int FLAG_INFERNO_ROCK = 4;

    public static Entity loadPlayer(int slotNumber, GameWindow gameWindow) {

        String sql = "SELECT * FROM saves WHERE id = ?";
        try (Connection conn = DbManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, slotNumber);
            ResultSet rs = pstmt.executeQuery();

            if (!rs.next()) return null;

            Player player = new Player(gameWindow, gameWindow.getKeyHandler(), gameWindow.getEntityFactory());
            player.setLoaded(true);

            player.getInventory().clear();
            player.setCurrentWeapon(null);
            player.setCurrentShield(null);

            // 基本ステータス設定
            player.setWorldX(rs.getInt("x"));
            player.setWorldY(rs.getInt("y"));
            int loadedMapId = 0;
            try {
                loadedMapId = rs.getInt("map_id");
            } catch (SQLException e) {
                System.err.println("WARNING: Failed to read map_id from ResultSet: " + e.getMessage());
            }
            System.out.println("DEBUG LOAD: Retrieved map_id from DB = " + loadedMapId);

            // もし DB から取れなかった場合の安全策（必要に応じて）
            if (loadedMapId <= 0) {
                loadedMapId = 1; // デフォルトをマップ1などにする場合
            }
            player.setMapId(loadedMapId);
            player.setLife(rs.getInt("hp"));
            player.setMaxLife(rs.getInt("max_hp"));
            player.setMana(rs.getInt("mp"));
            player.setMaxMana(rs.getInt("max_mp"));
            player.setLevel(rs.getInt("level"));
            player.setStrength(rs.getInt("strength"));
            player.setDexterity(rs.getInt("dexterity"));
            player.setExp(rs.getInt("exp"));
            player.setNextLevelExp(rs.getInt("next_exp"));
            player.setCoin(rs.getInt("coin"));

            try {
                int fragmentCount = rs.getInt("green_force_fragment");
                player.setGreenForceFragmentCount(fragmentCount);
            } catch (SQLException e) {
                // まだカラムが存在しない古いセーブデータ等のための安全策
                player.setGreenForceFragmentCount(0);
            }

            // ロード時に取得済みボスかけらキーの復元（INTビットフラグ）
            try {
                int bossFlags = rs.getInt("obtained_fragment_boss_keys");
                restoreObtainedBossKeys(player, bossFlags);
                System.out.println("DEBUG LOAD: Restored obtainedFragmentBossKeys flags = " + bossFlags);
            } catch (SQLException e) {
                try (Statement alterStmt = conn.createStatement()) {
                    alterStmt.execute("ALTER TABLE saves ADD COLUMN IF NOT EXISTS obtained_fragment_boss_keys INT NOT NULL DEFAULT 0");
                    System.out.println("INFO: Added obtained_fragment_boss_keys column without deleting DB.");
                } catch (SQLException alterEx) {
                    System.err.println("WARNING: Failed to add obtained_fragment_boss_keys column: " + alterEx.getMessage());
                }
            }

            // インベントリ復元
            loadInventory(conn, slotNumber, player, gameWindow);

            // 装備復元
            loadEquipment(conn, slotNumber, player, gameWindow);

            EntityFactory factory = new EntityFactory(gameWindow);
            ObjAura playerAura = (ObjAura) factory.create(new AuraType());
            if (playerAura != null) {
                if (player.getLife() == player.getMaxLife()) {
                    // オーラアクティブ持続時間3600秒タイマー開始
                    playerAura.activate(3600_000L);
                }
                player.setAura(playerAura);
            }

            // メタからプレイ時間を復元（SaveMeta は JSON ファイルに保存）
            try {
                // SaveManager.loadMeta は 0-based を受ける
                int metaIndex = slotNumber;
                SaveMeta meta = SaveManager.loadMeta(metaIndex);
                if (meta != null && meta.exists()) {
                    player.setPlayTimeSeconds(meta.getPlayTimeSeconds());
                    System.out.println("DEBUG: Restored playTimeSeconds="
                            + meta.getPlayTimeSeconds() + " for slotNumber " + slotNumber);
                } else {
                    // メタがない場合は DB 側に playTime を保存しているならそちらを使う（なければ 0 のまま）
                    System.out.println("DEBUG: No meta found for slotNumber "
                            + slotNumber + ", playTime left as default");
                }
            } catch (Exception e) {
                System.err.println("Warning: failed to restore playTimeSeconds for slotNumber "
                        + slotNumber + ": " + e.getMessage());
            }

            return player;

        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static boolean hasSaveData(int slot) {

        String sql = "SELECT 1 FROM saves WHERE id = ?";
        try (Connection conn = DbManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, slot);
            try (ResultSet rs = pstmt.executeQuery()) {
                // データがあれば true
                return rs.next();
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private static void loadInventory(Connection conn, int saveId, Entity player, GameWindow gameWindow) {
        String sql = "SELECT slot, type_id, count FROM inventory_items WHERE save_id = ? ORDER BY slot";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, saveId);
            try (ResultSet rs = pstmt.executeQuery()) {
                EntityFactory factory = new EntityFactory(gameWindow);
                List<Entity> inv = player.getInventory();
                inv.clear();

                while (rs.next()) {
                    int slot = rs.getInt("slot");
                    int typeId = rs.getInt("type_id");

                    int count = rs.getInt("count");
                    if (rs.wasNull() || count <= 0) count = 1; // NULL や 0 の扱い

                    EntityType type = findEntityTypeById(typeId);
                    if (type == null) {
                        System.err.println("DEBUG: Unknown typeId=" + typeId);
                        continue;
                    }

                    Entity item = factory.create(type);
                    if (item == null) {
                        System.err.println("DEBUG: create failed: typeId=" + typeId);
                        continue;
                    }

                    // デバッグ: 生成直後の状態
                    System.out.println("DEBUG before setAmount: name=" + item.getName()
                            + " stackable=" + item.isStackable()
                            + " max=" + item.getMaxStack()
                            + " amount=" + item.getAmount()
                            + " dbCount=" + count);

                    // スタック上限を先に設定してから setAmount
                    if (item.isStackable()) {
                        item.setMaxStack(determineMaxStackForType(typeId));
                        item.setAmount(Math.max(1, Math.min(count, item.getMaxStack())));
                    }

                    // スロット復元（List のサイズを伸ばしてセット）
                    while (inv.size() <= slot) inv.add(null);
                    inv.set(slot, item);

                    System.out.println("DEBUG after setAmount: name=" + item.getName()
                            + " amount=" + item.getAmount() + " max=" + item.getMaxStack());
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void loadEquipment(Connection conn, int saveId, Entity player, GameWindow gameWindow) {

        String sql = "SELECT * FROM equipment WHERE save_id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, saveId);
            ResultSet rs = pstmt.executeQuery();

            List<Entity> inv = player.getInventory();
            EntityFactory factory = new EntityFactory(gameWindow);

            while (rs.next()) {
                String itemType = rs.getString("item_type");
                EntityType type = findEntityTypeById(rs.getInt("type_id"));
                Entity found = null;
                for (Entity e : inv) {
                    if (e == null) continue;
                    EntityType et = e.getType();
                    if (et != null && et.typeId() == type.typeId()) {
                        found = e;
                        break;
                    }
                }
                if (found != null) {
                    if ("weapon".equals(itemType)) {
                        player.setCurrentWeapon(found);
                    } else if ("shield".equals(itemType)) {
                        player.setCurrentShield(found);
                    }
                } else {
                    // フォールバック: インベントリに見つからない場合は factory で作って装備にセットする
                    Entity equipped = factory.create(type);
                    if (equipped != null) {
                        if ("weapon".equals(itemType)) {
                            player.setCurrentWeapon(equipped);
                        } else if ("shield".equals(itemType)) {
                            player.setCurrentShield(equipped);
                        }
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // typeId → EntityType 変換
    private static EntityType findEntityTypeById(int typeId) {
        return switch (typeId) {
            case 0 -> new PlayerType();
            case 1 -> new NpcOldManType();
            case 2 -> new NpcMerChantType();
            case 3 -> new NpcSaveType();
            case 4 -> new NpcInnkeeperType();
            case 5 -> new NpcMalonyChickenType();
            case 6 -> new GreenSlimeType();
            case 7 -> new MintSoldierType();
            case 8 -> new GreenGoblinType();
            case 9 -> new CrabGuardianType();
            case 10 -> new InfernoRockType();
            case 11 -> new ChickenType();
            case 12 -> new ChestType();
            case 13 -> new SwordType();
            case 14 -> new AxeType();
            case 15 -> new ShieldType();
            case 16 -> new RedPotionType();
            case 17 -> new GreenPotionType();
            case 18 -> new BluePotionType();
            case 19 -> new BombType();
            case 20 -> new LanternType();
            case 21 -> new HeartType();
            case 22 -> new FireballType();
            case 23 -> new SwordProjectileType();
            case 24 -> new PickupOnlyType();
            case 25 -> new PotType();
            case 26 -> new RockType();
            case 27 -> new DoorType();
            case 28 -> new KeyType();
            case 29 -> new StoneType();
            case 30 -> new StoneBlockType();
            case 31 -> new AuraType();
            case 32 -> new VertBronzeType();
            case 33 -> new VertGreenType();
            case 34 -> new VertBlueType();
            case 35 -> new VertRedType();
            case 36 -> new VertSilverType();
            case 37 -> new VertGoldType();
            case 38 -> new FragmentType();
            default -> null;
        };
    }

    private static void restoreObtainedBossKeys(Player player, int flags) {
        if ((flags & FLAG_GREEN_GOBLIN) != 0) {
            System.out.println("[DEBUG]flags = " + flags);
            player.addObtainedFragmentBossKey("entity.type.GreenGoblinType");
        }
        if ((flags & FLAG_CRAB_GUARDIAN) != 0) {
            player.addObtainedFragmentBossKey("entity.type.CrabGuardianType");
        }
        if ((flags & FLAG_INFERNO_ROCK) != 0) {
            player.addObtainedFragmentBossKey("entity.type.InfernoRockType");
        }
    }

    private static int determineMaxStackForType(int typeId) {
        // 各消費アイテム
        return switch (typeId) {
            case 16, 17, 18, 28 -> 99;
            default -> 1;
        };
    }
}