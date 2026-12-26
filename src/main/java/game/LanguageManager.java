package game;

import window.GameWindow;

public final class LanguageManager {

    private final GameWindow gameWindow;

    public LanguageManager(GameWindow gameWindow) {
        this.gameWindow = gameWindow;
    }

    // translate
    public String tr(String key) {
        Language lang = (gameWindow != null) ? gameWindow.getLanguage() : Language.JA;
        boolean en = (lang == Language.EN);
        return switch (key) {
            case "title.load" -> en ? "LOAD GAME" : "ロードゲーム";
            case "title.new" -> en ? "NEW GAME" : "ニューゲーム";
            case "title.options" -> en ? "OPTIONS" : "オプション";
            case "title.exit" -> en ? "EXIT" : "終了";
            case "option.title" -> en ? "OPTIONS" : "オプション";
            case "option.back" -> en ? "Back to Title" : "タイトルに戻る";

            // キャラクター画面（ステータス）
            case "char.level" -> en ? "Level" : "レベル";
            case "char.life" -> en ? "HP" : "体力";
            case "char.strength" -> en ? "STR" : "力";
            case "char.dexterity" -> en ? "DEX" : "器用さ";
            case "char.attack" -> en ? "ATK" : "攻撃力";
            case "char.defense" -> en ? "DEF" : "防御力";
            case "char.exp" -> en ? "EXP" : "経験値";
            case "char.next_level" -> en ? "Next Lv" : "次のレベル";
            case "char.coin" -> en ? "Gold" : "所持金";
            case "char.right" -> en ? "RightHand" : "右手";
            case "char.left" -> en ? "LeftHand" : "左手";
            case "char.play_time" -> en ? "Play Time: " : "プレイ時間: ";
            case "char.no_save" -> en ? "Save Data: None" : "保存データ: なし";

            // 装備品やアイテム
            case "item.wood_axe" -> en ? "WoodAxe" : "木の斧";
            case "item.wood_shield" -> en ? "WoodShield" : "木の盾";
            case "item.normal_sword" -> en ? "NormalSword" : "普通の剣";
            case "item.red_potion" -> en ? "RedPotion" : "レッドポーション";
            case "item.blue_potion" -> en ? "BluePotion" : "ブルーポーション";
            case "item.green_potion" -> en ? "GreenPotion" : "グリーンポーション";
            case "item.lantern" -> en ? "Lantern" : "ランタン";
            case "item.primordial_forest_key" -> en ? "Primordial Forest Key" : "始原の森の鍵";

            // 装備品やアイテム description（説明欄）
            case "item.wood_axe.desc" -> en ? "Can cut down trees." : "木を切ることができる。";
            case "item.normal_sword.desc" -> en ? "An ordinary sword." : "ごく普通の剣。";
            case "item.wood_shield.desc" -> en ? "A sturdy wooden shield." : "丈夫な木の盾。";
            case "item.red_potion.desc" -> en ? "Restores \n 2 points of HP." : "体力を2回復する。";
            case "item.blue_potion.desc" -> en ? "Fully restores MP." : "魔力を全回復する。";
            case "item.green_potion.desc" -> en ? "Restores \n 20 points of MP." : "魔力を20回復する。";
            case "item.primordial_forest_key.desc" -> en ? "Opens a locked door." : "鍵のかかった扉を開ける。";
            default -> key;
        };
    }
}