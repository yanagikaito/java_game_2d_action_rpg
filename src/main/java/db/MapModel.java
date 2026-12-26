package db;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

/**
 * MapModel の修正版
 * - import の整理（DeserializationFeature を追加）
 * - loadEventsFromDb で events マップにも格納する（内部整合性）
 * - getAllEvents は allEvents を返すように統一
 */

public class MapModel {

    private final int width, height;
    private final int[][] tiles;
    // イベントは id -> MapEvent のマップと、順序保持用のリストを両方持つ
    private final Map<String, MapEvent> events = new HashMap<>();
    private final List<MapEvent> allEvents = new ArrayList<>();

    public MapModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.tiles = new int[height][width];
    }

    // DB からロードして both structures を更新する
    public void loadEventsFromDb(int mapId) {
        events.clear();
        allEvents.clear();

        ObjectMapper om = new ObjectMapper();
        om.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        String sql = "SELECT id, map_id, x, y, name, trigger_type, json FROM map_event WHERE map_id = ?";
        try (Connection conn = DbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, mapId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MapEvent ev = new MapEvent();
                    ev.setId(rs.getString("id"));
                    ev.setMapId(rs.getInt("map_id"));
                    ev.setX(rs.getInt("x"));
                    ev.setY(rs.getInt("y"));
                    ev.setName(rs.getString("name"));
                    ev.setTrigger(rs.getString("trigger_type"));

                    // JSON の復元（CLOB 対応・UTF-8）
                    byte[] raw = rs.getBytes("json");
                    String json = null;
                    if (raw != null) {
                        json = new String(raw, StandardCharsets.UTF_8);
                    } else {
                        json = rs.getString("json");
                    }

                    /**
                     * JSON 文字列から {@link MapEvent} を復元し、DB カラム優先で初期化した {@code ev} に
                     * 会話データ（日本語・英語）およびメタ情報を反映。
                     *
                     * <p>パースに失敗した場合はエラーログを標準エラー出力へ記録し、
                     * 既存の {@code ev} の状態（カラム値や未設定フィールド）を維持したまま処理を継続。</p>
                     *
                     * @param json {@code map_event.json} 列から取得した UTF-8 の JSON 文字列（{@code null} または空白可）
                     * @param om   不明プロパティを無視するよう構成済みの Jackson {@link ObjectMapper}
                     * @param ev   DB カラム（{@code id}、{@code map_id}、座標、名前、トリガー等）を反映済みの対象イベント
                     */

                    if (json != null && !json.isBlank()) {
                        try {
                            MapEvent parsed = om.readValue(json, MapEvent.class);
                            if (parsed.getDialogues() != null) ev.setDialogues(parsed.getDialogues());
                            if (parsed.getDialoguesEn() != null) ev.setDialoguesEn(parsed.getDialoguesEn());
                            if (parsed.getMeta() != null) ev.setMeta(parsed.getMeta());
                            // 必要なら他フィールドもコピー
                        } catch (Exception ex) {
                            System.err.println("Failed to parse json for event " + ev.getId() + ": " + ex.getMessage());
                        }
                    }

                    // JSONのパースが完了した後に、確実に mapId を合わせる
                    ev.setMapId(mapId);

                    // 両方のコレクションに格納して内部整合性を保つ
                    events.put(ev.getId(), ev);
                    allEvents.add(ev);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public int getTile(int x, int y) {
        return tiles[y][x];
    }

    public void setTile(int x, int y, int id) {
        if (x < 0 || x >= width || y < 0 || y >= height) return;
        tiles[y][x] = id;
    }

    public void addEvent(MapEvent e) {
        if (e == null || e.getId() == null) return;
        events.put(e.getId(), e);
        // 重複チェックしてから追加
        if (allEvents.stream().noneMatch(ev -> e.getId().equals(ev.getId()))) {
            allEvents.add(e);
        }
    }

    public MapEvent findEventAt(int tileX, int tileY) {
        for (MapEvent ev : allEvents) {
            if (ev == null) continue;
            if (ev.getX() == tileX && ev.getY() == tileY) {
                return ev;
            }
        }
        return null;
    }

    /**
     * 指定した座標のタイルIDを取得する
     */

    public MapEvent getEventById(String id) {
        if (id == null) return null;
        return events.get(id);
    }

    public void removeEvent(String id) {
        events.remove(id);
        allEvents.removeIf(ev -> id.equals(ev.getId()));
    }

    public MapEvent getEventAt(int x, int y) {
        return allEvents.stream()
                .filter(ev -> ev.getX() == x && ev.getY() == y)
                .findFirst().orElse(null);
    }

    // ここは events.values() ではなく allEvents を返す（順序が必要な場合に備える）
    public Collection<MapEvent> getAllEvents() {
        return Collections.unmodifiableList(allEvents);
    }

    public void clearEvents() {
        events.clear();
        allEvents.clear();
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}