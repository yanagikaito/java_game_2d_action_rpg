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
            case "gameover.title" -> en ? "GAME OVER" : "ゲームオーバー";
            case "gameover.retry" -> en ? "Retry" : "リトライ";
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
            case "item.normal_sword" -> en ? "Sword" : "普通の剣";
            case "item.red_potion" -> en ? "RedPotion" : "レッドポーション";
            case "item.blue_potion" -> en ? "BluePotion" : "ブルーポーション";
            case "item.green_potion" -> en ? "GreenPotion" : "グリーンポーション";
            case "item.lantern" -> en ? "Lantern" : "ランタン";
            case "item.primordial_forest_key" -> en ? "Primordial Forest Key" : "始原の森の鍵";

            // 装備品やアイテム description（説明欄）
            case "item.wood_axe.desc" -> en ? "Can cut down trees" : "木を切ることができる";
            case "item.normal_sword.desc" -> en ? "An ordinary sword" : "ごく普通の剣";
            case "item.wood_shield.desc" -> en ? "A sturdy wooden shield" : "丈夫な木の盾";
            case "item.red_potion.desc" -> en ? "Restores \n 2 points of HP" : "体力を2回復する";
            case "item.blue_potion.desc" -> en ? "Fully restores MP" : "魔力を全回復する";
            case "item.green_potion.desc" -> en ? "Restores \n 20 points of MP" : "魔力を20回復する";
            case "item.lantern.desc" -> en ? "Lights up  \n the surrounding area" : "周囲を照らす";
            case "item.primordial_forest_key.desc" -> en ? "Opens a locked door" : "鍵のかかった扉を開ける";
            default -> key;

            // サブクエスト関連
            case "quest.malony.remaining" -> en ? "Remaining: " : "残り: ";
            case "quest.malony.remaining_suffix" -> en ? " left" : "羽";
            case "quest.malony.completed_talk" ->
                    en ? "You really saved me. Thank you!" : "本当に助かったわ。ありがとう！";
            case "quest.malony.choice_title" -> en ? "Accept the quest?" : "クエストを受けますか？";
            case "quest.malony.choice_accept" -> en ? "Accept" : "受ける";
            case "quest.malony.choice_decline" -> en ? "Decline" : "断る";
            case "quest.malony.decline" ->
                    en ? "Talk to me again if you change your mind." : "気が変わったらまた話しかけてね。";
            case "quest.malony.accepted" -> en ? "Quest accepted!" : "クエストを受けた！";
            case "quest.malony.completed_title" -> en ? "Quest complete!" : "クエスト完了！";
            case "quest.malony.completed_reward" -> en ? "You received Veil." : "ヴェールを受け取ったよ。";

            // 商人や宿屋
            case "shop.choice_buy" -> en ? "Buy" : "買う";
            case "shop.choice_sell" -> en ? "Sell" : "売る";
            case "inn.choice_yes" -> en ? "Yes" : "休む";
            case "shop.choice_leave" -> en ? "Leave" : "去る";

            // 商人・ショップ購入メッセージ
            case "shop.buy.not_enough_coin" -> en ? "Not enough gold!" : "所持金が不足している!";
            case "shop.buy.inventory_full" -> en ? "You can't buy any more!" : "これ以上購入できない!!";
            case "shop.buy.success" -> en ? "Purchased!" : "購入しました";
            case "shop.back" -> en ? "[ESC] Back" : "[ESC] 戻る";

            // 商人・ショップ売却メッセージ
            case "shop.sell.no_item" -> en ? "No items to sell!" : "売却するアイテムがない!";
            case "shop.sell.equipped" -> en ? "You can't sell equipped items!" : "装備中のアイテムは売却できない!";
            case "shop.sell.one" -> en ? "Sold 1 %s." : "%s を1個売却した。";
            case "shop.sell.all" -> en ? "Sold %s." : "%s を売却した。";

            // ボス演出（称号・名前）
            case "boss.green_goblin.title" -> en ? "[ Guardian of the Primordial Forest ]" : "【 始原の森の守護者 】";
            case "boss.green_goblin.name" -> en ? "Green Goblin" : "グリーンゴブリン";
            case "boss.crab_guardian.title" -> en ? "[ Warden of the Azure Cavern ]" : "【 蒼海の洞窟の番人 】";
            case "boss.crab_guardian.name" -> en ? "Crab Guardian" : "クラブガーディアン";
            case "boss.inferno_rock.title" -> en ? "[ Overlord of the Scorching Desert ]" : "【 灼熱の砂漠の覇者 】";
            case "boss.inferno_rock.name" -> en ? "Inferno Rock" : "インフェルノロック";
            case "boss.default.title" -> en ? "[ BOSS ]" : "【 ボス 】";
        };
    }

    public boolean isEnglish() {
        Language lang = (gameWindow != null) ? gameWindow.getLanguage() : Language.JA;
        boolean en = (lang == Language.EN);
        return en;
    }
}