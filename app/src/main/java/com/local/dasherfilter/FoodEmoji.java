package com.local.dasherfilter;

import java.util.List;
import java.util.Locale;

/**
 * Deterministic, offline food and store emoji matching for customer delivery messages. No network call and no language
 * model: specific food items read on Dasher's screen take priority over the store's name, and multi-word phrases run
 * before single words so "ice cream" or "boba tea" pick their own icon.
 */
final class FoodEmoji {
    private FoodEmoji() {}

    /** Pair of a match phrase and the emoji it maps to; checked in order, most specific first. */
    private static final String[][] FOOD_PHRASES = {
            // Cold sweets & bakery phrases (before generic coffee/cream/bread)
            {"ice cream", "🍦"}, {"frozen yogurt", "🍦"}, {"soft serve", "🍦"}, {"milkshake", "🥤"},
            {"mcflurry", "🍦"}, {"blizzard", "🍦"}, {"sundae", "🍨"}, {"gelato", "🍨"}, {"sorbet", "🍨"},
            {"cinnamon roll", "🥐"}, {"chocolate chip", "🍪"}, {"funnel cake", "🍩"}, {"cheesecake", "🍰"},
            {"apple pie", "🥧"}, {"pumpkin pie", "🥧"}, {"pecan pie", "🥧"}, {"key lime", "🥧"},
            {"french toast", "🥞"}, {"hash brown", "🥔"}, {"breakfast burrito", "🌯"}, {"egg mcmuffin", "🍳"},
            {"breakfast sandwich", "🥪"}, {"biscuit and gravy", "🥐"},

            // Drinks (kept distinct so food + drink pairing works cleanly)
            {"bubble tea", "🧋"}, {"boba tea", "🧋"}, {"milk tea", "🧋"}, {"brown sugar", "🧋"},
            {"cold brew", "☕"}, {"iced coffee", "☕"}, {"iced latte", "☕"}, {"hot chocolate", "☕"},
            {"chai latte", "☕"}, {"matcha latte", "🍵"}, {"green tea", "🍵"}, {"iced tea", "🧋"},
            {"sweet tea", "🥤"}, {"root beer", "🥤"}, {"dr pepper", "🥤"}, {"mountain dew", "🥤"},
            {"orange juice", "🧃"}, {"apple juice", "🧃"}, {"fruit punch", "🥤"}, {"strawberry shake", "🥤"},
            {"chocolate shake", "🥤"}, {"vanilla shake", "🥤"}, {"pina colada", "🥤"},

            // Asian & noodle phrases
            {"pad thai", "🍜"}, {"lo mein", "🍜"}, {"chow mein", "🍜"}, {"fried rice", "🍚"},
            {"white rice", "🍚"}, {"brown rice", "🍚"}, {"sushi roll", "🍣"}, {"california roll", "🍣"},
            {"spicy tuna", "🍣"}, {"poke bowl", "🍣"}, {"dim sum", "🥟"}, {"spring roll", "🥟"},
            {"egg roll", "🥟"}, {"crab rangoon", "🥟"}, {"orange chicken", "🥡"}, {"general tso", "🥡"},
            {"kung pao", "🥡"}, {"sweet and sour", "🥡"}, {"butter chicken", "🍛"}, {"tikka masala", "🍛"},
            {"chicken curry", "🍛"}, {"garlic naan", "🫓"}, {"miso soup", "🍜"}, {"tonkotsu", "🍜"},

            // Mexican & Tex-Mex phrases
            {"burrito bowl", "🌯"}, {"crunchwrap", "🌮"}, {"carne asada", "🌮"}, {"chips and queso", "🧀"},
            {"chips and salsa", "🌮"}, {"chips and guac", "🥑"}, {"guacamole", "🥑"}, {"street taco", "🌮"},

            // Burgers, sandwiches, chicken & American phrases
            {"big mac", "🍔"}, {"quarter pounder", "🍔"}, {"baconator", "🍔"}, {"double cheeseburger", "🍔"},
            {"veggie burger", "🍔"}, {"turkey burger", "🍔"}, {"chicken sandwich", "🥪"}, {"grilled cheese", "🥪"},
            {"philly cheesesteak", "🥪"}, {"cheesesteak", "🥪"}, {"club sandwich", "🥪"}, {"pulled pork", "🍖"},
            {"baby back", "🍖"}, {"fried chicken", "🍗"}, {"chicken wings", "🍗"}, {"boneless wings", "🍗"},
            {"chicken tenders", "🍗"}, {"chicken nuggets", "🍗"}, {"chicken strips", "🍗"}, {"hot wings", "🍗"},
            {"buffalo wings", "🍗"}, {"hot dog", "🌭"}, {"corn dog", "🌭"}, {"chili dog", "🌭"},
            {"french fries", "🍟"}, {"curly fries", "🍟"}, {"waffle fries", "🍟"}, {"sweet potato fries", "🍟"},
            {"cheese fries", "🍟"}, {"tater tots", "🍟"}, {"onion rings", "🧅"}, {"mozzarella sticks", "🧀"},
            {"mac and cheese", "🧀"}, {"mac & cheese", "🧀"}, {"garlic bread", "🥖"}, {"breadsticks", "🥖"},
            {"caesar salad", "🥗"}, {"cobb salad", "🥗"}, {"greek salad", "🥗"}, {"acai bowl", "🥣"},
            {"grain bowl", "🥗"}, {"clam chowder", "🍲"}, {"tomato soup", "🍲"}, {"chicken noodle", "🍲"},
            {"fish and chips", "🐟"}, {"shrimp scampi", "🍤"}, {"lobster roll", "🦞"}, {"crab legs", "🦀"},
            {"pepperoni pizza", "🍕"}, {"cheese pizza", "🍕"}, {"deep dish", "🍕"}, {"flatbread pizza", "🍕"},
            {"chicken alfredo", "🍝"}, {"spaghetti", "🍝"}, {"fettuccine", "🍝"}, {"lasagna", "🍝"},
            {"ravioli", "🍝"}, {"penne", "🍝"}, {"rigatoni", "🍝"}, {"tortellini", "🍝"},
            {"dog food", "🐾"}, {"cat food", "🐾"}, {"cat litter", "🐾"}, {"pet food", "🐾"},
            {"flower bouquet", "💐"}, {"dozen roses", "💐"}
    };

    private static final String[][] FOOD_WORDS = {
            // Mains
            {"pizza", "🍕"}, {"calzone", "🍕"}, {"stromboli", "🍕"}, {"flatbread", "🍕"},
            {"taco", "🌮"}, {"tacos", "🌮"}, {"quesadilla", "🌮"}, {"nachos", "🌮"}, {"enchilada", "🌮"},
            {"fajita", "🌮"}, {"chalupa", "🌮"}, {"gordita", "🌮"}, {"taquito", "🌮"},
            {"burrito", "🌯"}, {"burritos", "🌯"}, {"wrap", "🌯"}, {"wraps", "🌯"}, {"gyro", "🌯"},
            {"shawarma", "🌯"}, {"falafel", "🧆"}, {"kebab", "🥙"}, {"pita", "🥙"},
            {"burger", "🍔"}, {"burgers", "🍔"}, {"cheeseburger", "🍔"}, {"whopper", "🍔"}, {"slider", "🍔"},
            {"sliders", "🍔"}, {"patty", "🍔"},
            {"fries", "🍟"}, {"fry", "🍟"}, {"tots", "🍟"},
            {"wings", "🍗"}, {"wing", "🍗"}, {"tenders", "🍗"}, {"nuggets", "🍗"}, {"drumstick", "🍗"},
            {"chicken", "🍗"}, {"rotisserie", "🍗"},
            {"sub", "🥪"}, {"subs", "🥪"}, {"sandwich", "🥪"}, {"sandwiches", "🥪"}, {"hoagie", "🥪"},
            {"panini", "🥪"}, {"grinder", "🥪"}, {"blt", "🥪"}, {"reuben", "🥪"}, {"cubano", "🥪"},
            {"hotdog", "🌭"}, {"bratwurst", "🌭"}, {"sausage", "🌭"},
            {"sushi", "🍣"}, {"sashimi", "🍣"}, {"nigiri", "🍣"}, {"maki", "🍣"}, {"poke", "🍣"},
            {"hibachi", "🍱"}, {"bento", "🍱"}, {"teriyaki", "🍱"}, {"tempura", "🍤"},
            {"ramen", "🍜"}, {"pho", "🍜"}, {"udon", "🍜"}, {"noodle", "🍜"}, {"noodles", "🍜"},
            {"dumpling", "🥟"}, {"dumplings", "🥟"}, {"gyoza", "🥟"}, {"wonton", "🥟"}, {"bao", "🥟"},
            {"curry", "🍛"}, {"biryani", "🍛"}, {"tikka", "🍛"}, {"masala", "🍛"}, {"vindaloo", "🍛"},
            {"bibimbap", "🍚"}, {"rice", "🍚"}, {"risotto", "🍚"},
            {"pasta", "🍝"}, {"gnocchi", "🍝"}, {"ziti", "🍝"}, {"linguine", "🍝"}, {"macaroni", "🍝"},
            {"steak", "🥩"}, {"ribeye", "🥩"}, {"sirloin", "🥩"}, {"filet", "🥩"}, {"brisket", "🥩"},
            {"bbq", "🍖"}, {"barbecue", "🍖"}, {"ribs", "🍖"}, {"pork", "🍖"},
            {"shrimp", "🍤"}, {"lobster", "🦞"}, {"crab", "🦀"}, {"salmon", "🐟"}, {"tilapia", "🐟"},
            {"cod", "🐟"}, {"catfish", "🐟"}, {"oyster", "🦪"}, {"seafood", "🦞"},
            {"salad", "🥗"}, {"salads", "🥗"}, {"greens", "🥗"}, {"soup", "🍲"}, {"chili", "🍲"},
            {"stew", "🍲"}, {"bowl", "🥣"},

            // Breakfast
            {"pancake", "🥞"}, {"pancakes", "🥞"}, {"waffle", "🧇"}, {"waffles", "🧇"},
            {"omelet", "🍳"}, {"omelette", "🍳"}, {"eggs", "🍳"}, {"egg", "🍳"}, {"bacon", "🥓"},
            {"bagel", "🥯"}, {"bagels", "🥯"}, {"croissant", "🥐"}, {"biscuit", "🥐"}, {"muffin", "🧁"},

            // Sweets & bakery
            {"donut", "🍩"}, {"donuts", "🍩"}, {"doughnut", "🍩"}, {"doughnuts", "🍩"}, {"churro", "🍩"},
            {"cookie", "🍪"}, {"cookies", "🍪"}, {"brownie", "🍫"}, {"brownies", "🍫"},
            {"cupcake", "🧁"}, {"cupcakes", "🧁"}, {"cake", "🍰"}, {"tiramisu", "🍰"}, {"cannoli", "🍰"},
            {"pie", "🥧"}, {"tart", "🥧"}, {"cobbler", "🥧"}, {"pastry", "🥐"}, {"macaron", "🍬"},
            {"pretzel", "🥨"}, {"popcorn", "🍿"},

            // Drinks
            {"coffee", "☕"}, {"latte", "☕"}, {"espresso", "☕"}, {"cappuccino", "☕"}, {"macchiato", "☕"},
            {"mocha", "☕"}, {"americano", "☕"}, {"frappuccino", "☕"}, {"cocoa", "☕"},
            {"boba", "🧋"}, {"matcha", "🍵"}, {"chai", "🍵"}, {"tea", "🧋"},
            {"smoothie", "🥤"}, {"shake", "🥤"}, {"slush", "🥤"}, {"slushie", "🥤"}, {"freeze", "🥤"},
            {"baja blast", "🥤"}, {"frappe", "🥤"}, {"lemonade", "🍋"},
            {"soda", "🥤"}, {"coke", "🥤"}, {"pepsi", "🥤"}, {"sprite", "🥤"}, {"fanta", "🥤"},
            {"dr pepper", "🥤"}, {"mountain dew", "🥤"}, {"root beer", "🥤"},
            {"gatorade", "🥤"}, {"juice", "🧃"}, {"horchata", "🥤"}, {"drink", "🥤"}, {"drinks", "🥤"},
            {"beverage", "🥤"}, {"water", "💧"},

            // Non-restaurant / specialty
            {"flowers", "💐"}, {"bouquet", "💐"}, {"roses", "💐"},
            {"medicine", "💊"}, {"pharmacy", "💊"}, {"rx", "💊"},
            {"grocery", "🛒"}, {"groceries", "🛒"}, {"produce", "🥬"}, {"milk", "🥛"}, {"bread", "🍞"}
    };

    private static final String[][] STORE_CHAINS = {
            // Pizza
            {"domino", "🍕"}, {"pizza hut", "🍕"}, {"papa john", "🍕"}, {"little caesars", "🍕"},
            {"marco's", "🍕"}, {"marcos", "🍕"}, {"blaze pizza", "🍕"}, {"mod pizza", "🍕"},
            {"papa murphy", "🍕"}, {"jet's pizza", "🍕"}, {"jets pizza", "🍕"}, {"donatos", "🍕"},
            {"larosa", "🍕"}, {"sbarro", "🍕"}, {"mellow mushroom", "🍕"}, {"round table", "🍕"},
            {"cicis", "🍕"}, {"hungry howie", "🍕"}, {"pizza", "🍕"},

            // Tacos & Burritos
            {"taco bell", "🌮"}, {"del taco", "🌮"}, {"torchy", "🌮"}, {"velvet taco", "🌮"},
            {"taco john", "🌮"}, {"taco cabana", "🌮"}, {"fuzzy's taco", "🌮"}, {"taco", "🌮"},
            {"chipotle", "🌯"}, {"qdoba", "🌯"}, {"moe's southwest", "🌯"}, {"moes southwest", "🌯"},
            {"baja fresh", "🌯"}, {"freebirds", "🌯"}, {"rubio", "🌮"}, {"el pollo loco", "🌮"},
            {"chuy", "🌮"}, {"on the border", "🌮"}, {"mexican", "🌮"}, {"taqueria", "🌮"},

            // Burgers
            {"mcdonald", "🍔"}, {"burger king", "🍔"}, {"wendy", "🍔"}, {"five guys", "🍔"},
            {"in-n-out", "🍔"}, {"shake shack", "🍔"}, {"whataburger", "🍔"}, {"culver", "🍔"},
            {"sonic", "🍔"}, {"smashburger", "🍔"}, {"red robin", "🍔"}, {"steak 'n shake", "🍔"},
            {"steak n shake", "🍔"}, {"white castle", "🍔"}, {"checkers", "🍔"}, {"rally's", "🍔"},
            {"carl's jr", "🍔"}, {"hardee", "🍔"}, {"jack in the box", "🍔"}, {"freddy's", "🍔"},
            {"habit burger", "🍔"}, {"fuddruckers", "🍔"}, {"johnny rockets", "🍔"}, {"burger", "🍔"},

            // Chicken & Wings
            {"chick-fil-a", "🍗"}, {"chick fil a", "🍗"}, {"popeyes", "🍗"}, {"kfc", "🍗"},
            {"raising cane", "🍗"}, {"zaxby", "🍗"}, {"wingstop", "🍗"}, {"buffalo wild wings", "🍗"},
            {"bojangles", "🍗"}, {"church's", "🍗"}, {"dave's hot chicken", "🍗"}, {"nando", "🍗"},
            {"slim chickens", "🍗"}, {"el pollo", "🍗"}, {"wing", "🍗"}, {"chicken", "🍗"},

            // Sandwiches & Subs
            {"subway", "🥪"}, {"jersey mike", "🥪"}, {"jimmy john", "🥪"}, {"firehouse subs", "🥪"},
            {"dibella", "🥪"}, {"penn station", "🥪"}, {"potbelly", "🥪"}, {"which wich", "🥪"},
            {"arby", "🥪"}, {"schlotzsky", "🥪"}, {"mcalister", "🥪"}, {"jason's deli", "🥪"},
            {"capriotti", "🥪"}, {"charleys", "🥪"}, {"deli", "🥪"}, {"subs", "🥪"}, {"sandwich", "🥪"},

            // Coffee, Boba & Donuts
            {"starbucks", "☕"}, {"dunkin", "🍩"}, {"dutch bros", "☕"}, {"peet's", "☕"},
            {"tim hortons", "☕"}, {"caribou", "☕"}, {"biggby", "☕"}, {"scooter's", "☕"},
            {"7 brew", "☕"}, {"philz", "☕"}, {"blue bottle", "☕"}, {"coffee", "☕"}, {"cafe", "☕"},
            {"café", "☕"}, {"espresso", "☕"},
            {"gong cha", "🧋"}, {"kung fu tea", "🧋"}, {"tiger sugar", "🧋"}, {"sharetea", "🧋"},
            {"ding tea", "🧋"}, {"boba", "🧋"},
            {"krispy kreme", "🍩"}, {"duck donuts", "🍩"}, {"shipley", "🍩"}, {"donut", "🍩"},
            {"einstein bros", "🥯"}, {"bruegger", "🥯"}, {"bagel", "🥯"},

            // Bakery, Cookies & Ice Cream
            {"crumbl", "🍪"}, {"insomnia cookies", "🍪"}, {"mrs. fields", "🍪"}, {"cookie", "🍪"},
            {"cinnabon", "🥐"}, {"nothing bundt", "🍰"}, {"cheesecake factory", "🍰"}, {"bakery", "🧁"},
            {"dairy queen", "🍦"}, {"baskin-robbins", "🍦"}, {"baskin robbins", "🍦"}, {"cold stone", "🍦"},
            {"ben & jerry", "🍦"}, {"graeter", "🍦"}, {"jeni's", "🍦"}, {"rita's", "🍧"},
            {"bruster", "🍦"}, {"handel's", "🍦"}, {"ice cream", "🍦"}, {"gelato", "🍨"},
            {"jamba", "🥤"}, {"smoothie king", "🥤"}, {"tropical smoothie", "🥤"}, {"smoothie", "🥤"},

            // Asian & Noodles
            {"panda express", "🥡"}, {"p.f. chang", "🥡"}, {"pf chang", "🥡"}, {"pei wei", "🥡"},
            {"benihana", "🍣"}, {"kura", "🍣"}, {"sushi", "🍣"}, {"ramen", "🍜"}, {"pho", "🍜"},
            {"noodles & company", "🍜"}, {"noodles and company", "🍜"}, {"thai", "🍜"}, {"chinese", "🥡"},
            {"indian", "🍛"}, {"hibachi", "🍱"}, {"teriyaki", "🍱"}, {"korean", "🍜"}, {"vietnamese", "🍜"},
            {"dumpling", "🥟"}, {"wok", "🥡"},

            // Italian & Pasta
            {"olive garden", "🍝"}, {"fazoli", "🍝"}, {"carrabba", "🍝"}, {"maggiano", "🍝"},
            {"buca di beppo", "🍝"}, {"italian", "🍝"}, {"pasta", "🍝"},

            // Breakfast
            {"ihop", "🥞"}, {"waffle house", "🧇"}, {"denny", "🥞"}, {"cracker barrel", "🥞"},
            {"bob evans", "🥞"}, {"first watch", "🍳"}, {"snooze", "🍳"}, {"perkins", "🥞"},
            {"original pancake", "🥞"}, {"breakfast", "🍳"},

            // Steak, BBQ, Seafood & Salads
            {"outback", "🥩"}, {"texas roadhouse", "🥩"}, {"longhorn", "🥩"}, {"ruth's chris", "🥩"},
            {"mission bbq", "🍖"}, {"dickey's", "🍖"}, {"famous dave", "🍖"}, {"city barbeque", "🍖"},
            {"bbq", "🍖"}, {"barbeque", "🍖"}, {"barbecue", "🍖"}, {"steakhouse", "🥩"},
            {"red lobster", "🦞"}, {"long john silver", "🐟"}, {"captain d", "🐟"}, {"bonefish", "🐟"},
            {"joe's crab", "🦀"}, {"seafood", "🦞"},
            {"panera", "🥗"}, {"sweetgreen", "🥗"}, {"cava", "🥗"}, {"saladworks", "🥗"},
            {"chopt", "🥗"}, {"crisp & green", "🥗"}, {"salad", "🥗"},
            {"chili's", "🍽️"}, {"applebee", "🍽️"}, {"tgi fridays", "🍽️"}, {"yard house", "🍽️"},
            {"portillo", "🌭"}, {"wienerschnitzel", "🌭"}, {"skyline chili", "🍝"}, {"gold star chili", "🍝"},

            // Grocery, Convenience, Pharmacy, Retail, Pets, Flowers
            {"target", "🛒"}, {"walmart", "🛒"}, {"kroger", "🛒"}, {"aldi", "🛒"}, {"meijer", "🛒"},
            {"publix", "🛒"}, {"safeway", "🛒"}, {"albertsons", "🛒"}, {"trader joe", "🛒"},
            {"whole foods", "🛒"}, {"costco", "🛒"}, {"sam's club", "🛒"}, {"wegmans", "🛒"},
            {"h-e-b", "🛒"}, {"heb", "🛒"}, {"sprouts", "🛒"}, {"food lion", "🛒"}, {"giant eagle", "🛒"},
            {"hy-vee", "🛒"}, {"winn-dixie", "🛒"}, {"dashmart", "🛒"}, {"grocery", "🛒"}, {"market", "🛒"},
            {"cvs", "🛍️"}, {"walgreens", "🛍️"}, {"rite aid", "🛍️"}, {"pharmacy", "💊"},
            {"7-eleven", "🛍️"}, {"wawa", "🥪"}, {"sheetz", "🥪"}, {"speedway", "🛍️"},
            {"circle k", "🛍️"}, {"quiktrip", "🛍️"}, {"casey's", "🍕"}, {"dollar general", "🛍️"},
            {"family dollar", "🛍️"}, {"five below", "🛍️"}, {"total wine", "🍷"}, {"liquor", "🍾"},
            {"petsmart", "🐾"}, {"petco", "🐾"}, {"pet supplies", "🐾"},
            {"florist", "💐"}, {"flowers", "💐"}, {"edible arrangements", "🍓"},
            {"best buy", "🛍️"}, {"sephora", "🛍️"}, {"ulta", "🛍️"}, {"lowe's", "🛍️"},
            {"home depot", "🛍️"}, {"autozone", "🛍️"}, {"staples", "🛍️"}, {"office depot", "🛍️"}
    };

    private static final String[] DRINK_HINTS = {
            "drink", "drinks", "soda", "coke", "pepsi", "sprite", "fanta", "lemonade", "shake",
            "milkshake", "smoothie", "slush", "slushie", "tea", "boba", "coffee", "latte", "espresso",
            "cappuccino", "macchiato", "mocha", "frappuccino", "cold brew", "juice", "horchata",
            "beverage", "fountain", "gatorade", "root beer", "dr pepper", "mountain dew", "iced"
    };

    private static final String[] DRINK_EMOJIS = {"☕", "🧋", "🍵", "🥤", "🧃", "💧", "🍋"};

    /**
     * One or two complementary emojis for this order: the best specific match from the food items read on screen
     * (paired with a drink/side emoji if clearly present), else the store's chain/category emoji, else a shopping cart
     * or plate fallback.
     */
    static String forOrder(List<String> foodItems, String storeName, boolean shopping) {
        return forOrderExcluding(foodItems, storeName, shopping, null, true);
    }

    /**
     * Picks one unused food/store emoji (or up to two when {@code allowPair} is true) while strictly avoiding every
     * emoji in {@code used}. Returns "" if every matching order emoji was already used in this conversation.
     */
    static String forOrderExcluding(List<String> foodItems, String storeName, boolean shopping,
                                    java.util.Set<String> used, boolean allowPair) {
        List<String> candidates = collectOrderEmojis(foodItems, storeName, shopping);
        String primary = null;
        String secondary = null;
        for (String candidate : candidates) {
            if (isUsed(candidate, used)) continue;
            if (primary == null) {
                primary = candidate;
                if (!allowPair) break;
            } else if (secondary == null && !candidate.equals(primary)) {
                if (isDrinkEmoji(candidate) != isDrinkEmoji(primary)
                        || ("🍔".equals(primary) && "🍟".equals(candidate))
                        || ("🍟".equals(primary) && "🍔".equals(candidate))) {
                    secondary = candidate;
                    break;
                }
            }
        }
        if (primary == null) return "";
        if (secondary != null && !secondary.equals(primary)) {
            if (isDrinkEmoji(primary) && !isDrinkEmoji(secondary)) return secondary + primary;
            return primary + secondary;
        }
        return primary;
    }

    /** Ordered list of distinct order emojis: specific food items first, then store chain, then category fallback. */
    static List<String> collectOrderEmojis(List<String> foodItems, String storeName, boolean shopping) {
        List<String> out = new java.util.ArrayList<>();
        if (foodItems != null) {
            for (String item : foodItems) {
                String match = matchFood(item);
                if (match != null && !out.contains(match)) out.add(match);
            }
        }
        String store = matchStore(storeName);
        if (store != null && !out.contains(store)) out.add(store);
        if (out.isEmpty()) out.add(shopping ? "🛒" : "🍽️");
        return out;
    }

    /** Picks the first emoji from {@code candidates} that has not been used yet in this conversation, or "". */
    static String pickUnused(java.util.Set<String> used, String... candidates) {
        if (candidates == null) return "";
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isEmpty() && !isUsed(candidate, used)) {
                return candidate;
            }
        }
        return "";
    }

    /** Extracts every emoji cluster present in {@code text} (including variation selectors and ZWJ sequences). */
    static java.util.Set<String> extractEmojis(String text) {
        java.util.Set<String> found = new java.util.LinkedHashSet<>();
        if (text == null || text.isEmpty()) return found;
        int i = 0;
        int len = text.length();
        while (i < len) {
            int cp = text.codePointAt(i);
            int next = i + Character.charCount(cp);
            if (isEmojiStart(cp)) {
                StringBuilder cluster = new StringBuilder();
                cluster.appendCodePoint(cp);
                while (next < len) {
                    int ncp = text.codePointAt(next);
                    if (ncp == 0xFE0F || ncp == 0xFE0E || (ncp >= 0x1F3FB && ncp <= 0x1F3FF)) {
                        cluster.appendCodePoint(ncp);
                        next += Character.charCount(ncp);
                    } else if (ncp == 0x200D && next + 1 < len) {
                        cluster.appendCodePoint(ncp);
                        next += Character.charCount(ncp);
                        int joined = text.codePointAt(next);
                        cluster.appendCodePoint(joined);
                        next += Character.charCount(joined);
                    } else {
                        break;
                    }
                }
                found.add(canonicalEmoji(cluster.toString()));
            }
            i = next;
        }
        return found;
    }

    static boolean isUsed(String emoji, java.util.Set<String> used) {
        if (emoji == null || emoji.isEmpty() || used == null || used.isEmpty()) return false;
        return used.contains(canonicalEmoji(emoji)) || used.contains(emoji);
    }

    private static String canonicalEmoji(String raw) {
        return raw.replace("\uFE0F", "").replace("\uFE0E", "");
    }

    private static boolean isEmojiStart(int cp) {
        return (cp >= 0x1F300 && cp <= 0x1FAFF)
                || (cp >= 0x2600 && cp <= 0x27BF)
                || (cp >= 0x231A && cp <= 0x23FF);
    }

    /** Whether the order's items or store clearly indicate drinks. */
    static boolean hasDrink(List<String> foodItems, String storeName) {
        if (foodItems != null) {
            for (String item : foodItems) {
                if (containsAnyWordOrPhrase(normalize(item), DRINK_HINTS)) return true;
            }
        }
        String storeEmoji = matchStore(storeName);
        return storeEmoji != null && isDrinkEmoji(storeEmoji);
    }

    static String matchFood(String raw) {
        String text = normalize(raw);
        if (text.isEmpty()) return null;
        for (String[] pair : FOOD_PHRASES) {
            if (containsPhrase(text, pair[0])) return pair[1];
        }
        for (String[] pair : FOOD_WORDS) {
            if (containsWord(text, pair[0])) return pair[1];
        }
        return null;
    }

    static String matchStore(String raw) {
        String text = normalize(raw);
        if (text.isEmpty()) return null;
        for (String[] pair : STORE_CHAINS) {
            if (pair[0].indexOf(' ') >= 0 || pair[0].indexOf('-') >= 0 || pair[0].indexOf('\'') >= 0) {
                if (containsPhrase(text, pair[0])) return pair[1];
            } else {
                if (containsWord(text, pair[0]) || text.contains(pair[0])) return pair[1];
            }
        }
        return null;
    }

    private static boolean isDrinkEmoji(String emoji) {
        for (String drink : DRINK_EMOJIS) if (drink.equals(emoji)) return true;
        return false;
    }

    private static boolean containsAnyWordOrPhrase(String text, String[] hints) {
        if (text.isEmpty()) return false;
        for (String hint : hints) {
            if (hint.indexOf(' ') >= 0 ? containsPhrase(text, hint) : containsWord(text, hint)) return true;
        }
        return false;
    }

    private static boolean containsPhrase(String text, String phrase) {
        int at = text.indexOf(phrase);
        while (at >= 0) {
            boolean leftOk = at == 0 || !Character.isLetterOrDigit(text.charAt(at - 1));
            int end = at + phrase.length();
            boolean rightOk = end == text.length() || !Character.isLetterOrDigit(text.charAt(end));
            if (leftOk && rightOk) return true;
            at = text.indexOf(phrase, at + 1);
        }
        return false;
    }

    private static boolean containsWord(String text, String word) {
        return containsPhrase(text, word);
    }

    private static String normalize(String raw) {
        if (raw == null) return "";
        return raw.replace('’', '\'').toLowerCase(Locale.US).replaceAll("\\s+", " ").trim();
    }
}
