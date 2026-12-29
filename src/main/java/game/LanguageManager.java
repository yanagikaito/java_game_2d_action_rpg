package game;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import window.GameWindow;

/**
 * JSON リソースから読み込んだ翻訳テーブルを管理し、現在の言語設定に応じた文字列を提供するクラス。
 *
 * <p>起動時に {@code /lang/ja.json} および {@code /lang/en.json} を読み込み、
 * 言語コードごとの不変マップ（{@link Map#copyOf(Map)}）として保持する。
 * 指定されたキーが現在の言語テーブルに存在しない場合は、既定言語（{@link Language#JA}）へ
 * フォールバックし、それも存在しない場合はキー文字列をそのまま返す。</p>
 *
 * <p>翻訳テーブルの保持には {@link ConcurrentHashMap} を使用しており、
 * 複数スレッドからの同時参照に対応している。</p>
 */

public final class LanguageManager {

    private static final String DEFAULT_LANG = Language.JA.code();
    private static final Type STRING_MAP_TYPE =
            TypeToken.getParameterized(Map.class, String.class, String.class).getType();

    private final GameWindow gameWindow;
    private final Gson gson = new Gson();
    private final Map<String, Map<String, String>> tablesByLang = new ConcurrentHashMap<>();

    public LanguageManager(GameWindow gameWindow) {
        this.gameWindow = gameWindow;
        registerLanguage(Language.JA.code(), "/lang/ja.json");
        registerLanguage(Language.EN.code(), "/lang/en.json");
    }

    // translate
    public String tr(String key) {
        String lang = currentLanguageCode();
        Map<String, String> table = tablesByLang.get(lang);
        if (table != null && table.containsKey(key)) {
            return table.get(key);
        }

        Map<String, String> fallback = tablesByLang.get(DEFAULT_LANG);
        return (fallback != null) ? fallback.getOrDefault(key, key) : key;
    }

    public boolean isEnglish() {
        return Language.EN.code().equals(currentLanguageCode());
    }

    private String currentLanguageCode() {
        Language lang = (gameWindow != null && gameWindow.getLanguage() != null)
                ? gameWindow.getLanguage()
                : Language.JA;
        return lang.code();
    }

    private void registerLanguage(String langCode, String resourcePath) {
        Map<String, String> entries = loadJsonMap(resourcePath);
        tablesByLang.put(langCode, Map.copyOf(entries));
    }

    private Map<String, String> loadJsonMap(String resourcePath) {
        try (InputStream in = LanguageManager.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return Map.of();
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                Map<String, String> parsed = gson.fromJson(reader, STRING_MAP_TYPE);
                return (parsed != null) ? parsed : Map.of();
            }
        } catch (IOException | JsonSyntaxException e) {
            System.err.println(
                    "Failed to load language JSON: " + resourcePath + " (" + e.getMessage() + ")"
            );
            return Map.of();
        }
    }
}