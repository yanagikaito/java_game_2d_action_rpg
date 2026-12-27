package ui.state.trade;

import frame.FrameApp;
import game.GameState;
import game.LanguageManager;
import key.KeyHandler;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;

import static ui.state.trade.TradeOptionConstants.*;

public final class TradeMenuState implements TradeScreenState {

    private final TradeScreenContext tradeScreenContext;
    private LanguageManager languageManager;
    private boolean skipNextEnter = true;

    public TradeMenuState(TradeScreenContext tradeScreenContext) {
        this.tradeScreenContext = tradeScreenContext;
        this.languageManager = tradeScreenContext.gw().getLanguageManager();
    }

    @Override
    public void handleKey(int code) {
        KeyHandler keyHandler = tradeScreenContext.kh();
        List<String> options = getOptions();

        if (skipNextEnter && code == KeyEvent.VK_ENTER) {
            skipNextEnter = false;
            keyHandler.clearAllKeys();
            return;
        }
        skipNextEnter = true;

        // カーソル移動（上下のみ）
        if (code == KeyEvent.VK_W && keyHandler.getCommandNum() > 0) {
            keyHandler.setCommandNum(keyHandler.getCommandNum() - 1);
        }
        if (code == KeyEvent.VK_S && keyHandler.getCommandNum() < options.size() - 1) {
            keyHandler.setCommandNum(keyHandler.getCommandNum() + 1);
        }

        // 決定
        if (code == KeyEvent.VK_ENTER) {
            switch (keyHandler.getCommandNum()) {
                case BUY -> tradeScreenContext.setState(new TradeBuyState(tradeScreenContext));
                case SELL -> tradeScreenContext.setState(new TradeSellState(tradeScreenContext));
                case EXIT -> {
                    keyHandler.clearAllKeys();
                    keyHandler.setCommandNum(0);
                    tradeScreenContext.gw().setGameState(GameState.PLAY);
                }
            }
        }
    }

    private List<String> getOptions() {
        LanguageManager lm = (languageManager != null)
                ? languageManager
                : tradeScreenContext.gw().getLanguageManager();
        if (lm == null) {
            return List.of("買う", "売る", "去る");
        }
        return List.of(
                lm.tr("shop.choice_buy"),
                lm.tr("shop.choice_sell"),
                lm.tr("shop.choice_leave")
        );
    }

    @Override
    public void draw(Graphics2D g2) {

        int tileSize = FrameApp.getTileSize();
        int cmd = tradeScreenContext.kh().getCommandNum();
        List<String> options = getOptions();

        tradeScreenContext.ui().drawDialogueScreen(g2);
        tradeScreenContext.ui().drawSubWindow(g2, tileSize * 12, tileSize * 5, tileSize * 3, (int) (tileSize * 3.5));

        int x = tileSize * 13, y = tileSize * 6;
        for (int i = 0; i < options.size(); i++) {
            g2.drawString(options.get(i), x, y + tileSize * i);
            if (i == cmd) {
                g2.drawString(">", x - 24, y + tileSize * i);
            }
        }
    }
}