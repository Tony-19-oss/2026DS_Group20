package com.example.tavilysearch.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class KeywordMapper {

    private static final List<List<String>> BRAWLER_NAME_GROUPS = List.of(
            List.of("Shelly", "雪莉"),
            List.of("Colt", "柯爾特"),
            List.of("Bull", "狂牛"),
            List.of("Brock", "布洛克"),
            List.of("Rico", "彈射"),
            List.of("Spike", "史派克"),
            List.of("Barley", "保力"),
            List.of("Jessie", "潔西"),
            List.of("Nita", "妮塔"),
            List.of("Dynamike", "爆破麥克"),
            List.of("El Primo", "艾爾普里莫"),
            List.of("Mortis", "莫提斯"),
            List.of("Crow", "鴉"),
            List.of("Poco", "波可"),
            List.of("Bo", "鷹獵人 爆"),
            List.of("Piper", "小辣椒"),
            List.of("Pam", "帕姆"),
            List.of("Tara", "塔拉"),
            List.of("Darryl", "達里爾"),
            List.of("Penny", "佩妮"),
            List.of("Frank", "法蘭克"),
            List.of("Gene", "吉恩"),
            List.of("Tick", "滴答"),
            List.of("Leon", "里昂"),
            List.of("Rosa", "羅莎"),
            List.of("Carl", "卡爾"),
            List.of("Bibi", "嗶嗶"),
            List.of("8-Bit", "比特8號"),
            List.of("Sandy", "沙迪", "莎迪"),
            List.of("Bea", "碧兒"),
            List.of("Emz", "艾謎"),
            List.of("Mr. P"),
            List.of("Max", "麥克絲"),
            List.of("Jacky", "賈姬"),
            List.of("Gale", "格爾"),
            List.of("Nani", "納妮"),
            List.of("Sprout", "芽芽"),
            List.of("Surge", "奔騰"),
            List.of("Colette", "葛蕾特"),
            List.of("Amber", "安珀"),
            List.of("Lou", "阿魯"),
            List.of("Byron", "拜倫"),
            List.of("Edgar", "艾德加"),
            List.of("Ruffs", "拉夫"),
            List.of("Stu", "駛徒"),
            List.of("Belle", "蓓爾"),
            List.of("Squeak", "斯威克"),
            List.of("Grom", "葛羅姆"),
            List.of("Buzz", "霸子"),
            List.of("Griff", "格里夫"),
            List.of("Ash", "阿信"),
            List.of("Meg", "梅格"),
            List.of("Lola", "蘿拉"),
            List.of("Fang", "范"),
            List.of("Eve", "異芙"),
            List.of("Janet", "珍娜"),
            List.of("Bonnie", "邦妮"),
            List.of("Otis", "歐提斯"),
            List.of("Sam", "山姆"),
            List.of("Gus", "格斯"),
            List.of("Buster", "巴斯特"),
            List.of("Chester", "查斯特"),
            List.of("Gray", "蓋瑞"),
            List.of("Mandy", "曼蒂"),
            List.of("R-T"),
            List.of("Willow", "葳洛"),
            List.of("Maisie", "麥希"),
            List.of("Hank", "漢克"),
            List.of("Cordelius", "康迪留斯"),
            List.of("Doug", "道格"),
            List.of("Pearl", "珀爾"),
            List.of("Chuck", "查克"),
            List.of("Charlie", "查莉"),
            List.of("Mico", "米可"),
            List.of("Kit", "凱特"),
            List.of("Larry & Lawrie", "賴瑞和羅瑞"),
            List.of("Melodie", "美樂蒂"),
            List.of("Angelo", "安傑洛"),
            List.of("Draco", "德拉古"),
            List.of("Lily", "莉莉"),
            List.of("Berry", "貝瑞"),
            List.of("Clancy", "克蘭西"),
            List.of("Moe", "莫"),
            List.of("Kenji", "賢治"),
            List.of("Shade", "謝德"),
            List.of("Juju", "茱茱"),
            List.of("Buzz Lightyear", "巴斯光年"),
            List.of("Meeple", "謎寶"),
            List.of("Ollie", "奧利"),
            List.of("Lumi", "露米"),
            List.of("Finx", "芬克斯"),
            List.of("Jae-Yong", "載勇"),
            List.of("Kaze", "小風"),
            List.of("Alli", "愛莉"),
            List.of("Trunk", "特朗克"),
            List.of("Mina", "蜜娜"),
            List.of("Ziggy", "茲奇"),
            List.of("Pierce", "皮爾斯"),
            List.of("Gigi", "琪琪"),
            List.of("Glowy", "格魯伊"),
            List.of("Sirius", "西里烏斯"),
            List.of("Najia", "娜吉亞"),
            List.of("Damian", "達米安"),
            List.of("Starr Nova", "絲塔諾娃"),
            List.of("Bolt", "博爾特"),
            List.of("Nori", "憲"),
            List.of("Wendy", "溫蒂"),
            List.of("Cosmo", "科斯莫"),
            List.of("Vince", "文斯"));
    private static final Map<String, List<String>> ENTITY_ALIASES = createEntityAliases();

    private Map<String, List<String>> dict = new HashMap<>();

    public KeywordMapper() {
        BRAWLER_NAME_GROUPS.forEach(group -> addGroup(group.toArray(String[]::new)));
        addGroup("寶石", "寶石爭霸戰", "寶石爭霸", "Gem Grab", "Gems");
        addGroup("荒野決鬥", "吃雞", "Showdown", "Solo Showdown", "Duo Showdown",
                "單人荒野決鬥", "雙人荒野決鬥");
        addGroup("亂鬥足球", "Brawl Ball", "足球", "足球模式");
        addGroup("陣容", "攻略", "強度", "Meta", "Tier List", "Win Rate", "Comp", "Build",
                "Team Composition", "Team Comp", "Best Brawlers", "Best Build",
                "Pick Rate", "Brawler Ranking");
        addGroup("地圖", "Map", "Maps");
        addGroup("荒野亂鬥", "Brawl Stars");
        addGroup("星徽", "Star Power", "Star Powers");
        addGroup("配件", "Gadget", "Gadgets");
        addGroup("極限威能", "Hypercharge");
        addGroup("排位", "Ranked", "Power League");
        addGroup("獎盃", "Trophy", "Trophies");
        addGroup("齒輪", "Gear", "Gears");
        addGroup("金庫攻防戰", "Heist");
        addGroup("賞金獵人", "Bounty", "搶星");
        addGroup("熱區爭奪", "Hot Zone");
        addGroup("淘汰賽", "Knockout");
        addGroup("機甲入侵", "Robo Rumble", "Robot Rumble");
        addGroup("攻城機甲", "Siege");
        addGroup("首領之戰", "Boss Fight", "Boss Battle");
        addGroup("大怪獸之戰", "Big Game", "Big Boss");
        addGroup("超級城鎮大暴走", "Super City Rampage");
        addGroup("孤星大亂鬥", "Lone Star");
        addGroup("終極淘汰賽", "Wipeout");
        addGroup("決鬥", "Duels", "Duel");
        addGroup("籃球大亂鬥", "Basket Brawl");
        addGroup("排球大亂鬥", "Volley Brawl");
        addGroup("運送貨物", "Payload");
        addGroup("奪旗", "Present Plunder");
        addGroup("獵人", "Hunters");
        addGroup("獎盃搶奪", "Trophy Thieves");
        addGroup("彩球大亂鬥", "Paintbrawl");
        addGroup("三人荒野決鬥", "Trio Showdown");
        addGroup("五對五", "5v5", "5 vs 5", "5-versus-5");
        addGroup("三對三", "3v3", "3 vs 3", "3-versus-3");

        addGroup("傷害", "Damage", "DPS", "Damage Per Second");
        addGroup("生命值", "Health", "HP", "Hit Points");
        addGroup("治療", "Heal", "Healing", "Recovery");
        addGroup("超級技能", "Super", "Supers", "Ultimate", "Special Ability");
        addGroup("超級技能充能", "Super Charge", "Charge Rate", "Super Charge Rate");
        addGroup("攻擊距離", "Range", "Attack Range");
        addGroup("移動速度", "Movement Speed", "Move Speed");
        addGroup("裝填速度", "Reload Speed", "Reload Time", "Reload");
        addGroup("彈藥", "Ammo", "Ammunition");
        addGroup("投射物", "Projectile", "Projectiles", "Bullet", "Bullets");
        addGroup("範圍傷害", "Area Damage", "Splash Damage", "AOE", "Area of Effect");
        addGroup("破牆", "Wall Break", "Wall Breaker", "Break Walls");
        addGroup("擊退", "Knockback", "Knock Back");
        addGroup("暈眩", "Stun", "Stun Effect");
        addGroup("緩速", "Slow", "Slowdown");
        addGroup("護盾", "Shield", "Shields");
        addGroup("傷害減免", "Damage Reduction", "Damage Resistance");
        addGroup("隱身", "Invisibility", "Stealth");
        addGroup("坦克", "Tank", "Tanks", "Tank Brawler");
        addGroup("射手", "Marksman", "Sniper", "Sharpshooter");
        addGroup("刺客", "Assassin", "Assassins");
        addGroup("輔助", "Support", "Support Brawler");
        addGroup("投擲手", "Thrower", "Artillery", "Throwing Brawler");
        addGroup("控場", "Controller", "Control Brawler");
        addGroup("鬥士", "Damage Dealer", "Fighter", "Fighter Brawler");
        addGroup("對線", "Lane", "Laning");
        addGroup("反制", "Counter", "Counters", "Counter Pick", "Counterpick");
        addGroup("對戰分析", "Matchup", "Matchups");
        addGroup("禁用率", "Ban Rate");
        addGroup("選角禁用", "Ban Pick", "Draft", "Drafting");

        addGroup("金幣", "Coins", "Coin");
        addGroup("能量點數", "Power Points", "Power Point");
        addGroup("戰力等級", "Power Level", "Power Levels", "Brawler Level");
        addGroup("星妙幣", "Bling");
        addGroup("星妙之路", "Starr Road");
        addGroup("亂鬥通行券", "Brawl Pass", "Brawl Pass Plus");
        addGroup("星妙驚喜", "Starr Drop", "Starr Drops", "Star Drop", "Star Drops");
        addGroup("聲望", "Fame");
        addGroup("經驗值", "XP", "Experience Points", "Player XP");
        addGroup("造型", "Skin", "Skins", "Brawler Skin");
        addGroup("任務", "Quest", "Quests", "Daily Quest", "Season Quest");
        addGroup("俱樂部", "Club", "Clubs", "Club League");
        addGroup("賽季", "Season", "Seasons", "Season Reset");
        addGroup("活動輪替", "Event Rotation", "Daily Events", "Game Mode Rotation");
        addGroup("限時模式", "Limited-Time Mode", "Limited Time Mode", "LTM");
    }

    public List<String> getMappedKeywords(String input) {
        if (input == null || input.isBlank()) {
            return List.of();
        }

        Set<String> mapped = new LinkedHashSet<>();
        mapped.add(input);
        String normalizedInput = normalize(input);
        for (Map.Entry<String, List<String>> entry : dict.entrySet()) {
            if (matchesTerm(normalizedInput, normalize(entry.getKey()))) {
                mapped.add(entry.getKey());
                mapped.addAll(entry.getValue());
            }
        }
        return new ArrayList<>(mapped);
    }

    public boolean hasKnownKeyword(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String normalizedInput = normalize(input);
        return dict.keySet().stream().map(this::normalize)
                .anyMatch(normalizedKey -> matchesTerm(normalizedInput, normalizedKey));
    }

    public static List<String> getEntityAliases(String input) {
        if (input == null || input.isBlank()) {
            return List.of();
        }
        String normalizedInput = input.trim().toLowerCase(Locale.ROOT);
        return ENTITY_ALIASES.entrySet().stream()
                .filter(entry -> containsAlias(normalizedInput, entry.getKey()))
                .max((left, right) ->
                        Integer.compare(left.getKey().length(), right.getKey().length()))
                .map(Map.Entry::getValue)
                .orElseGet(List::of);
    }

    public static List<String> getTargetTerms(String input) {
        List<String> aliases = getEntityAliases(input);
        if (!aliases.isEmpty()) {
            return aliases;
        }
        return input == null || input.isBlank() ? List.of() : List.of(input.trim());
    }

    public static String quoteTargetQuery(String input) {
        List<String> aliases = getEntityAliases(input);
        if (aliases.isEmpty()) {
            return input == null || input.isBlank()
                    ? ""
                    : "\"" + input.trim() + "\"";
        }
        String remainingQuery = input;
        for (String alias : aliases) {
            remainingQuery = Pattern.compile(
                    Pattern.quote(alias),
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                    .matcher(remainingQuery)
                    .replaceAll(" ");
        }
        List<String> orderedAliases = new ArrayList<>(aliases);
        orderedAliases.sort((left, right) -> Integer.compare(
                aliasPosition(input, left),
                aliasPosition(input, right)));
        String quotedAliases = orderedAliases.stream()
                .map(alias -> "\"" + alias + "\"")
                .reduce((first, second) -> first + " OR " + second)
                .orElseThrow();
        String aliasQuery = orderedAliases.size() > 1
                ? "(" + quotedAliases + ")"
                : quotedAliases;
        String remainingTerms = remainingQuery.trim().replaceAll("\\s+", " ");
        return remainingTerms.isEmpty() ? aliasQuery : aliasQuery + " " + remainingTerms;
    }

    public Set<String> getKnownTerms() {
        Set<String> terms = new LinkedHashSet<>();
        dict.forEach((key, values) -> {
            terms.add(key);
            terms.addAll(values);
        });
        return terms;
    }

    public Set<String> getAllKeywords() {
        return getKnownTerms();
    }

    private void addGroup(String... keywords) {
        List<String> group = List.of(keywords);
        for (String keyword : group) {
            List<String> relatedKeywords = new ArrayList<>(group);
            relatedKeywords.remove(keyword);
            dict.put(keyword, relatedKeywords);
        }
    }

    private static Map<String, List<String>> createEntityAliases() {
        Map<String, List<String>> aliases = new HashMap<>();
        for (List<String> group : BRAWLER_NAME_GROUPS) {
            for (String name : group) {
                aliases.put(name.trim().toLowerCase(Locale.ROOT), group);
            }
        }
        return Map.copyOf(aliases);
    }

    private boolean matchesTerm(String query, String term) {
        if (query.equals(term)) {
            return true;
        }
        if (containsHan(term)) {
            String compactQuery = query.replaceAll("\\s+", "");
            String compactTerm = term.replaceAll("\\s+", "");
            return compactQuery.length() >= 2
                    && (compactQuery.contains(compactTerm) || compactTerm.contains(compactQuery));
        }
        return containsAlias(query, term)
                || query.length() >= 3 && term.startsWith(query + " ");
    }

    private static boolean containsAlias(String query, String alias) {
        if (containsHan(alias)) {
            return query.replaceAll("\\s+", "")
                    .contains(alias.replaceAll("\\s+", ""));
        }
        Pattern pattern = Pattern.compile(
                "(?<![A-Za-z0-9])" + Pattern.quote(alias) + "(?![A-Za-z0-9])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        return pattern.matcher(query).find();
    }

    private static int aliasPosition(String input, String alias) {
        String normalizedInput = input.toLowerCase(Locale.ROOT);
        String normalizedAlias = alias.toLowerCase(Locale.ROOT);
        int position = normalizedInput.indexOf(normalizedAlias);
        if (position < 0) {
            position = normalizedInput.replaceAll("\\s+", "")
                    .indexOf(normalizedAlias.replaceAll("\\s+", ""));
        }
        return position < 0 ? Integer.MAX_VALUE : position;
    }

    private static boolean containsHan(String value) {
        return value.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN);
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
