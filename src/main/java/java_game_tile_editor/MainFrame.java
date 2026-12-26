package java_game_tile_editor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import db.DbManager;
import db.MapEvent;
import db.MapModel;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class MainFrame extends JFrame {

    private final ObjectMapper om = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private static final int maxScreenCol = 17;
    private static final int maxScreenRow = 32;
    private static final int tileSize = createSize();
    private static final int screenWidth = tileSize * maxScreenRow;
    private static final int screenHeight = tileSize * maxScreenCol;
    private final MapModel model = new MapModel(50, 50);
    private final JComboBox<Integer> selector;
    private int currentMapId = 1;
    private final Map<Integer, Image> tileImages = new HashMap<>();
    private final MapCanvas canvas;

    private int selectedTileX = -1;
    private int selectedTileY = -1;

    private final Image eventIcon;
    private final JPanel propertyPanel = new JPanel();
    private String lastShownEventId = null;

    private JComboBox<MapEvent> eventSelector;
    private boolean updatingEventSelector = false; // プログラム更新時の無限ループ防止
    private final JPanel propertyContentPanel = new JPanel(new BorderLayout());

    public MainFrame() throws Exception {
        DbManager.initSchema();
        loadTiles();

        // マップ表示のアイコン
        Image tmp = null;
        try (InputStream is = getClass().getResourceAsStream("/icons/event.png")) {
            if (is != null) {
                tmp = ImageIO.read(is);
            }
        }
        Image tmpChest = null;
        try (InputStream is = getClass().getResourceAsStream("/tile_editor/objects/chest.png")) {
            if (is != null) {
                tmpChest = ImageIO.read(is);
            }
        }
        Image tmpPot = null;
        try (InputStream is = getClass().getResourceAsStream("/tile_editor/objects/pot.png")) {
            if (is != null) {
                tmpPot = ImageIO.read(is);
            }
        }
        Image tmpDoor = null;
        try (InputStream is = getClass().getResourceAsStream("/tile_editor/objects/door_plant_primeval.png")) {
            if (is != null) {
                tmpDoor = ImageIO.read(is);
            }
        }
        Image tmpKey = null;
        try (InputStream is = getClass().getResourceAsStream("/tile_editor/objects/primeval_forest_key.png")) {
            if (is != null) {
                tmpKey = ImageIO.read(is);
            }
        }
        Image tmpStoneBlock = null;
        try (InputStream is = getClass().getResourceAsStream("/tile_editor/objects/push_stone_block.png")) {
            if (is != null) {
                tmpStoneBlock = ImageIO.read(is);
            }
        }
        eventIcon = tmp;
        canvas = new MapCanvas(model, tileImages);
        if (eventIcon != null) canvas.setEventIcon(eventIcon);
        if (tmpChest != null) canvas.setChestImage(tmpChest);
        if (tmpPot != null) canvas.setPotImage(tmpPot);
        if (tmpDoor != null) canvas.setDoorImage(tmpDoor);
        if (tmpKey != null) canvas.setKeyImage(tmpKey);
        if (tmpStoneBlock != null) canvas.setStoneBlockImage(tmpStoneBlock);

        // イベントリスナーを登録する
        canvas.setSelectionListener(ev -> {
            if (ev != null) {
                selectedTileX = ev.getX();
                selectedTileY = ev.getY();
                syncEventSelector(ev.getX(), ev.getY(), ev.getId());
            } else {
                syncEventSelector(selectedTileX >= 0 ? selectedTileX : null,
                        selectedTileY >= 0 ? selectedTileY : null,
                        null);
            }
        });

        JButton importTxt = new JButton("Import TXT");
        importTxt.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            int ret = fc.showOpenDialog(MainFrame.this);
            if (ret == JFileChooser.APPROVE_OPTION) {
                File f = fc.getSelectedFile();
                try {
                    importWorldTxtToModel(f.toPath());
                    canvas.repaint();
                    JOptionPane.showMessageDialog(MainFrame.this, "Import completed: " + f.getName());
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(MainFrame.this, "Import failed: " + ex.getMessage());
                }
            }
        });


        JPanel control = new JPanel();

        JButton eventTool = new JButton("Event");
        eventTool.addActionListener(e -> canvas.setTool("event"));
        control.add(eventTool);

        // オブジェクト・インタラクティブ配置用ボタン群 ---
        JButton chestTool = new JButton("Chest");
        chestTool.addActionListener(e -> {
            canvas.setTool("chest"); // 宝箱モード
        });
        control.add(chestTool);

        JButton potTool = new JButton("Pot");
        potTool.addActionListener(e -> {
            canvas.setTool("pot"); // 壺
        });
        control.add(potTool);

        JButton doorTool = new JButton("Door");
        doorTool.addActionListener(e -> {
            canvas.setTool("door_plant_primeval"); // ドア
        });
        control.add(doorTool);

        JButton keyTool = new JButton("Key");
        keyTool.addActionListener(e -> {
            canvas.setTool("plant_primeval_key"); // 鍵
        });
        control.add(keyTool);

        JButton stoneBlockTool = new JButton("stoneBlock");
        stoneBlockTool.addActionListener(e -> {
            canvas.setTool("push_stone_block"); // 石のブロック
        });
        control.add(stoneBlockTool);

        // --- タイルボタン群を横スクロール可能にする ---
        JPanel tilePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        List<Integer> sortedIds = new ArrayList<>(tileImages.keySet());
        Collections.sort(sortedIds);
        for (int id : sortedIds) {
            Image img = tileImages.get(id);
            ImageIcon icon = new ImageIcon(img.getScaledInstance(24, 24, Image.SCALE_SMOOTH));
            JButton b = new JButton(icon);
            // ラムダで安全に使うため final にする
            final int tileId = id;
            b.addActionListener(e -> canvas.setSelectedTile(tileId));
            tilePanel.add(b);
        }
        JScrollPane tileScroll = new JScrollPane(tilePanel,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        tileScroll.setPreferredSize(new Dimension(600, 60));
        control.add(tileScroll);

        eventSelector = new JComboBox<>();
        eventSelector.setRenderer(new DefaultListCellRenderer() {

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof db.MapEvent ev) {
                    String evName = (ev.getName() == null || ev.getName().isBlank()) ? "(no name)" : ev.getName();
                    setText(evName + " [" + ev.getId() + "] (" + ev.getX() + "," + ev.getY() + ")");
                }
                return this;
            }
        });

        eventSelector.addActionListener(e -> {
            if (updatingEventSelector) return;
            Object selected = eventSelector.getSelectedItem();
            if (selected instanceof db.MapEvent ev) {
                lastShownEventId = null;
                showProperties(ev);
                canvas.repaint();
            }
        });

        propertyPanel.setLayout(new BorderLayout());
        propertyPanel.setPreferredSize(new Dimension(260, 400));
        propertyPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        propertyPanel.setBackground(new Color(0xF7F7F7));
        propertyPanel.setOpaque(true);
        propertyPanel.add(eventSelector, BorderLayout.NORTH);
        propertyPanel.add(propertyContentPanel, BorderLayout.CENTER);

        selector = new JComboBox<>(new Integer[]{1, 2, 3, 4, 5});
        selector.setSelectedItem(currentMapId);
        selector.addActionListener(e -> {
            currentMapId = (Integer) selector.getSelectedItem();
            loadMap(currentMapId);
        });
        control.add(new JLabel("Map ID:"));
        control.add(selector);

        JButton save = new JButton("Save");
        save.addActionListener(e -> saveMap(currentMapId));
        JButton load = new JButton("Load");
        load.addActionListener(e -> loadMap(currentMapId));
        control.add(save);
        control.add(load);
        control.add(importTxt);

        setLayout(new BorderLayout());
        add(control, BorderLayout.NORTH);
        add(new JScrollPane(canvas), BorderLayout.CENTER);
        add(propertyPanel, BorderLayout.EAST);

        this.setFocusable(true);
        setSize(screenWidth, screenHeight);
        setResizable(false);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    private void syncEventSelector(Integer focusX, Integer focusY, String selectEventId) {

        if (eventSelector == null) return;
        updatingEventSelector = true;
        try {
            eventSelector.removeAllItems();
            java.util.List<db.MapEvent> list = new java.util.ArrayList<>();
            if (focusX != null && focusY != null) {
                for (db.MapEvent ev : model.getAllEvents()) {
                    if (ev.getX() == focusX && ev.getY() == focusY) {
                        list.add(ev);
                    }
                }
            }
            if (list.isEmpty()) {
                list.addAll(model.getAllEvents());
            }

            db.MapEvent selected = null;
            for (db.MapEvent ev : list) {
                eventSelector.addItem(ev);
                if (selectEventId != null && selectEventId.equals(ev.getId())) {
                    selected = ev;
                }
            }
            if (selected != null) {
                eventSelector.setSelectedItem(selected);
            } else if (eventSelector.getItemCount() > 0) {
                eventSelector.setSelectedIndex(0);
            }
        } finally {
            updatingEventSelector = false;
        }
    }

    private void importWorldTxtToModel(java.nio.file.Path txtPath) throws Exception {
        java.util.List<String> lines = java.nio.file.Files.readAllLines(txtPath, java.nio.charset.StandardCharsets.UTF_8);
        // 空行を除去
        java.util.List<String> trimmed = new java.util.ArrayList<>();
        for (String l : lines) {
            String t = l.trim();
            if (!t.isEmpty()) trimmed.add(t);
        }
        int rows = trimmed.size();
        if (rows == 0) throw new IllegalStateException("入力ファイルが空です");
        String[] firstParts = trimmed.get(0).split("\\s+");
        int cols = firstParts.length;

        // rowMajor[y][x]
        int[][] rowMajor = new int[rows][cols];
        for (int y = 0; y < rows; y++) {
            String[] parts = trimmed.get(y).split("\\s+");
            if (parts.length != cols) throw new IllegalStateException("行長が不揃いです y=" + y);
            for (int x = 0; x < cols; x++) {
                rowMajor[y][x] = Integer.parseInt(parts[x]);
            }
        }

        // colMajor[x][y] に転置して model にセット（model は MapModel(50,50) を想定）
        if (cols != model.getWidth() || rows != model.getHeight()) {
            // サイズが違う場合は警告するが、可能なら縮小/拡張ロジックを入れても良い
            int confirm = JOptionPane.showConfirmDialog(this,
                    "入力サイズがモデルと一致しません (file: " + cols + "x" + rows + ", model: " + model.getWidth() + "x" + model.getHeight() + "). 続行しますか？",
                    "Size mismatch", JOptionPane.YES_NO_OPTION);
            if (confirm != JOptionPane.YES_OPTION) return;
        }

        for (int x = 0; x < Math.min(cols, model.getWidth()); x++) {
            for (int y = 0; y < Math.min(rows, model.getHeight()); y++) {
                int tileId = rowMajor[y][x]; // rowMajor[y][x] -> (x,y)
                model.setTile(x, y, tileId); // model expects (x,y)
            }
        }

        // 検証ログ（先頭3列の先頭5行を表示）
        StringBuilder sb = new StringBuilder();
        sb.append("Imported: cols=").append(cols).append(" rows=").append(rows).append("\n");
        for (int sx = 0; sx < Math.min(3, cols); sx++) {
            sb.append("col[").append(sx).append("][0..4] = ");
            for (int sy = 0; sy < Math.min(5, rows); sy++) {
                sb.append(model.getTile(sx, sy));
                if (sy + 1 < Math.min(5, rows)) sb.append(",");
            }
            sb.append("\n");
        }
        System.out.println(sb.toString());
    }

    private void loadTiles() {

        for (int id = 0; id < 30; id++) {

            try (InputStream is = getClass().getResourceAsStream("/tile_editor/tiles/" + id + ".png")) {
                if (is == null) {
                    System.err.println("tile_editor/tiles" + id + ".png");
                } else {
                    BufferedImage img = ImageIO.read(is);
                    tileImages.put(id, img);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    // プロパティ表示メソッド
    // 置き換え用: showProperties
    private void showProperties(MapEvent ev) {

        if (ev != null && ev.getId() != null && ev.getId().equals(lastShownEventId)) return;
        lastShownEventId = (ev == null) ? null : ev.getId();

        propertyContentPanel.removeAll();

        if (ev == null) {
            propertyContentPanel.add(new JLabel("No event selected"), BorderLayout.CENTER);
            propertyContentPanel.revalidate();
            propertyContentPanel.repaint();
            return;
        }

        System.out.println("showProperties for: " + ev.getId() + " x=" + ev.getX() + " y=" + ev.getY());

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;

        form.add(new JLabel("ID: " + ev.getId()), c);

        c.gridy++;
        c.gridwidth = 1;
        form.add(new JLabel("Name:"), c);
        c.gridx = 1;
        JTextField nameField = new JTextField(ev.getName() == null ? "" : ev.getName());
        form.add(nameField, c);

        c.gridx = 0;
        c.gridy++;
        form.add(new JLabel("Trigger:"), c);
        c.gridx = 1;
        JComboBox<String> triggerBox = new JComboBox<>(new String[]{"interact", "touch", "auto"});
        triggerBox.setSelectedItem(ev.getTrigger() == null ? "interact" : ev.getTrigger());
        form.add(triggerBox, c);

        // --- Dialogues list (JA / EN タブ) ---
        c.gridx = 0;
        c.gridy++;
        c.gridwidth = 2;
        form.add(new JLabel("Dialogues (lines):"), c);

        DefaultListModel<String> listModelJa = new DefaultListModel<>();
        if (ev.getDialogues() != null) {
            ev.getDialogues().forEach(listModelJa::addElement);
        }
        JList<String> dlgListJa = new JList<>(listModelJa);
        dlgListJa.setVisibleRowCount(6);

        DefaultListModel<String> listModelEn = new DefaultListModel<>();
        if (ev.getDialoguesEn() != null) {
            ev.getDialoguesEn().forEach(listModelEn::addElement);
        }
        JList<String> dlgListEn = new JList<>(listModelEn);
        dlgListEn.setVisibleRowCount(6);

        JTabbedPane dlgTabs = new JTabbedPane();
        dlgTabs.addTab("JA (日本語)", new JScrollPane(dlgListJa));
        dlgTabs.addTab("EN (English)", new JScrollPane(dlgListEn));

        c.gridy++;
        c.weightx = 1.0;
        c.weighty = 1.0;
        c.fill = GridBagConstraints.BOTH;
        form.add(dlgTabs, c);
        c.weighty = 0;
        c.fill = GridBagConstraints.HORIZONTAL;

        // Add / Edit / Remove ボタン（今開いているタブに対して操作する）
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));

        JButton addLine = new JButton("Add line");
        addLine.addActionListener(a -> {
            DefaultListModel<String> target = (dlgTabs.getSelectedIndex() == 1) ? listModelEn : listModelJa;
            String line = JOptionPane.showInputDialog(MainFrame.this, "New dialogue line:");
            if (line != null && !line.isEmpty()) target.addElement(line);
        });

        JButton editLine = new JButton("Edit selected");
        editLine.addActionListener(a -> {
            boolean isEn = (dlgTabs.getSelectedIndex() == 1);
            JList<String> targetList = isEn ? dlgListEn : dlgListJa;
            DefaultListModel<String> targetModel = isEn ? listModelEn : listModelJa;
            int idx = targetList.getSelectedIndex();
            if (idx >= 0) {
                String cur = targetModel.get(idx);
                String line = JOptionPane.showInputDialog(MainFrame.this, "Edit dialogue line:", cur);
                if (line != null) targetModel.set(idx, line);
            }
        });

        JButton removeLine = new JButton("Remove selected");
        removeLine.addActionListener(a -> {
            boolean isEn = (dlgTabs.getSelectedIndex() == 1);
            JList<String> targetList = isEn ? dlgListEn : dlgListJa;
            DefaultListModel<String> targetModel = isEn ? listModelEn : listModelJa;
            int idx = targetList.getSelectedIndex();
            if (idx >= 0) targetModel.remove(idx);
        });

        btnRow.add(addLine);
        btnRow.add(editLine);
        btnRow.add(removeLine);
        c.gridy++;
        form.add(btnRow, c);

        // --- Quest settings ---
        c.gridy++;
        c.gridwidth = 1;
        c.gridx = 0;
        JCheckBox offerBox = new JCheckBox("Quest offered", ev.isQuestOffered());
        form.add(offerBox, c);
        c.gridx = 1;
        JCheckBox acceptedBox = new JCheckBox("Quest accepted", ev.isQuestAccepted());
        form.add(acceptedBox, c);

        c.gridx = 0;
        c.gridy++;
        JCheckBox completedBox = new JCheckBox("Quest completed", ev.isQuestCompleted());
        form.add(completedBox, c);

        // reward field in meta
        c.gridx = 0;
        c.gridy++;
        c.gridwidth = 1;
        form.add(new JLabel("Reward :"), c);
        c.gridx = 1;
        String rewardStr = "";
        if (ev.getMeta() != null && ev.getMeta().get("reward") != null) {
            rewardStr = String.valueOf(ev.getMeta().get("reward"));
        }
        JTextField rewardField = new JTextField(rewardStr);
        form.add(rewardField, c);

        // Apply button
        JButton apply = new JButton("Apply");
        apply.addActionListener(a -> {
            ev.setName(nameField.getText());
            ev.setTrigger((String) triggerBox.getSelectedItem());

            // 日本語セリフを保存
            List<String> newDialoguesJa = new ArrayList<>();
            for (int i = 0; i < listModelJa.size(); i++) newDialoguesJa.add(listModelJa.get(i));
            ev.setDialogues(newDialoguesJa);

            // 英語セリフを保存
            List<String> newDialoguesEn = new ArrayList<>();
            for (int i = 0; i < listModelEn.size(); i++) newDialoguesEn.add(listModelEn.get(i));
            ev.setDialoguesEn(newDialoguesEn);

            ev.setQuestOffered(offerBox.isSelected());
            ev.setQuestAccepted(acceptedBox.isSelected());
            ev.setQuestCompleted(completedBox.isSelected());

            // meta の reward をセット（数値変換）
            java.util.Map<String, Object> meta = ev.getMeta() == null ? new java.util.HashMap<>() : ev.getMeta();
            try {
                if (!rewardField.getText().isBlank()) {
                    meta.put("reward", Integer.parseInt(rewardField.getText().trim()));
                } else {
                    meta.remove("reward");
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(MainFrame.this, "Reward must be a number");
            }
            ev.setMeta(meta);

            canvas.repaint();
            // 永続化（Save ボタンを押す運用ならここは不要。即保存したければ有効化）
            saveMap(currentMapId);

            System.out.println("Applied properties to event: " + ev.getId() + " name=" + ev.getName() + " trigger=" + ev.getTrigger());
        });

        propertyContentPanel.add(form, BorderLayout.CENTER);
        propertyContentPanel.add(apply, BorderLayout.SOUTH);
        propertyContentPanel.revalidate();
        propertyContentPanel.repaint();
    }

    private void saveMap(int mapId) {

        try (Connection conn = DbManager.getConnection()) {
            conn.setAutoCommit(false);

            // 既存のタイルデータを一度削除
            try (PreparedStatement delTile = conn.prepareStatement("DELETE FROM map_tile WHERE map_id=?")) {
                delTile.setInt(1, mapId);
                delTile.executeUpdate();
            }

            // 現在のモデルにある全タイルの情報をデータベースに保存
            try (PreparedStatement psTile = conn.prepareStatement(
                    "INSERT INTO map_tile(map_id, x, y, tile_id) VALUES(?,?,?,?)")) {
                for (int x = 0; x < model.getWidth(); x++) {
                    for (int y = 0; y < model.getHeight(); y++) {
                        int tileId = model.getTile(x, y);
                        psTile.setInt(1, mapId);
                        psTile.setInt(2, x);
                        psTile.setInt(3, y);
                        psTile.setInt(4, tileId);
                        psTile.addBatch();
                    }
                }
                psTile.executeBatch();
            }

            // 既存のイベントデータを一度削除
            try (PreparedStatement delEvent = conn.prepareStatement("DELETE FROM map_event WHERE map_id=?")) {
                delEvent.setInt(1, mapId);
                delEvent.executeUpdate();
            }

            // イベントを一括で保存（MERGE）
            try (PreparedStatement psEv = conn.prepareStatement(
                    "MERGE INTO map_event(id,map_id,x,y,name,trigger_type,json) KEY(id) VALUES(?,?,?,?,?,?,?)")) {
                for (db.MapEvent ev : model.getAllEvents()) {
                    ev.setMapId(mapId);

                    psEv.setString(1, ev.getId());
                    psEv.setInt(2, mapId);
                    psEv.setInt(3, ev.getX());
                    psEv.setInt(4, ev.getY());
                    psEv.setString(5, ev.getName());
                    psEv.setString(6, ev.getTrigger());

                    String json = null;
                    try {
                        json = om.writeValueAsString(ev);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }

                    if (json == null) {
                        psEv.setNull(7, java.sql.Types.VARCHAR);
                    } else {
                        psEv.setBytes(7, json.getBytes(StandardCharsets.UTF_8));
                    }
                    psEv.addBatch();
                }
                psEv.executeBatch();
            }

            conn.commit();

            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Save completed (map + events)."));
        } catch (Exception e) {
            e.printStackTrace();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Save failed: " + e.getMessage()));
        }
    }

    private void loadMap(int mapId) {

        try {
            System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));
        } catch (Exception e) {
            e.printStackTrace();
        }

        try (Connection conn = DbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT x,y,tile_id FROM map_tile WHERE map_id=?")) {
            ps.setInt(1, mapId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    model.setTile(rs.getInt("x"), rs.getInt("y"), rs.getInt("tile_id"));
                }
            }

            // イベント読み込み
            try (PreparedStatement psEv = conn.prepareStatement("SELECT id,x,y,name,trigger_type,json FROM map_event WHERE map_id=?")) {
                psEv.setInt(1, mapId);
                try (ResultSet rs = psEv.executeQuery()) {
                    model.clearEvents();
                    while (rs.next()) {
                        String id = rs.getString("id");
                        int x = rs.getInt("x");
                        int y = rs.getInt("y");
                        byte[] raw = rs.getBytes("json");
                        String json;
                        if (raw != null) {
                            json = new String(raw, java.nio.charset.StandardCharsets.UTF_8);
                        } else {
                            json = rs.getString("json"); // フォールバック
                        }
                        System.out.println("map_event row id=" + id + " raw_json_len=" + (json == null ? "null" : json.length()));
                        System.out.println("raw_json_preview=" + (json == null ? "null" : (json.length() > 500 ? json.substring(0, 500) + "..." : json)));
                        db.MapEvent ev = null;

                        if (json != null && !json.isBlank()) {
                            try {
                                // JSON から MapEvent に復元
                                ev = om.readValue(json, db.MapEvent.class);
                            } catch (Exception ex) {
                                // パース失敗時はログを出してフォールバックで最低限の情報をセット
                                ex.printStackTrace();
                                ev = new db.MapEvent(id, x, y);
                                ev.setName(rs.getString("name"));
                                ev.setTrigger(rs.getString("trigger_type"));
                            }
                        } else {
                            // json が無ければ従来どおり最低限の情報で作る
                            ev = new db.MapEvent(id, x, y);
                            ev.setName(rs.getString("name"));
                            ev.setTrigger(rs.getString("trigger_type"));
                        }

                        // ★ 【ここに追加】JSONから読んだ後もフォールバックの時も、確実に mapId を合わせる
                        ev.setMapId(mapId);

                        model.addEvent(ev);
                    }
                }
            }
            lastShownEventId = null;
            canvas.repaint();
            syncEventSelector(null, null, null);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static int createSize() {
        int originalTileSize = 16;
        int scale = 3;
        return originalTileSize * scale;
    }
}