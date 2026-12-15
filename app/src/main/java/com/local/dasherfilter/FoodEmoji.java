package com.local.dasherfilter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Deterministic, offline food and store emoji matching for customer delivery messages. No network call and no language
 * model: specific food items read on Dasher's screen take priority and are never padded with a guessed chain emoji.
 * When item text is unavailable, only unambiguous specialty chains receive a specific item icon; broad multi-menu
 * restaurants use a neutral dining icon, convenience/retail stores use a bag icon, and unknown stores omit the icon.
 */
final class FoodEmoji {
    private FoodEmoji() {}

    /** Pair of a match phrase and the emoji it maps to; checked in order, most specific first. */
    private static final String[][] FOOD_PHRASES = {
            // Cold sweets & bakery phrases (before generic coffee/cream/bread)
            {"ice cream", "🍦"}, {"frozen yogurt", "🍦"}, {"soft serve", "🍦"}, {"milkshake", "🥤"},
            {"mcflurry", "🍦"}, {"blizzard", "🍦"}, {"sundae", "🍨"}, {"gelato", "🍨"}, {"sorbet", "🍨"},
            {"chocolate chip cookie", "🍪"}, {"chocolate chip cookies", "🍪"}, {"funnel cake", "🍩"},
            {"cheesecake", "🍰"}, {"apple pie", "🥧"}, {"pumpkin pie", "🥧"}, {"pecan pie", "🥧"},
            {"key lime pie", "🥧"}, {"french toast", "🥞"}, {"hash brown", "🥔"}, {"hash browns", "🥔"},
            {"breakfast burrito", "🌯"}, {"egg mcmuffin", "🍳"}, {"breakfast sandwich", "🥪"},

            // Drinks (kept distinct so food + drink pairing works cleanly)
            {"bubble tea", "🧋"}, {"boba tea", "🧋"}, {"milk tea", "🧋"},
            {"brown sugar boba", "🧋"}, {"brown sugar milk tea", "🧋"},
            {"cold brew", "☕"}, {"iced coffee", "☕"}, {"iced latte", "☕"}, {"hot chocolate", "☕"},
            {"chai latte", "☕"}, {"matcha latte", "🍵"}, {"green tea", "🍵"}, {"iced tea", "🥤"},
            {"sweet tea", "🥤"}, {"root beer", "🥤"}, {"dr pepper", "🥤"}, {"mountain dew", "🥤"},
            {"baja blast", "🥤"}, {"orange juice", "🧃"}, {"apple juice", "🧃"}, {"fruit punch", "🥤"},
            {"strawberry shake", "🥤"}, {"chocolate shake", "🥤"}, {"vanilla shake", "🥤"}, {"pina colada", "🥤"},

            // Asian & noodle phrases
            {"pad thai", "🍜"}, {"lo mein", "🍜"}, {"chow mein", "🍜"}, {"fried rice", "🍚"},
            {"white rice", "🍚"}, {"brown rice", "🍚"}, {"rice bowl", "🍚"}, {"noodle bowl", "🍜"},
            {"sushi roll", "🍣"}, {"california roll", "🍣"}, {"spicy tuna", "🍣"}, {"poke bowl", "🍣"},
            {"dim sum", "🥟"}, {"spring roll", "🥟"}, {"egg roll", "🥟"}, {"crab rangoon", "🥟"},
            {"orange chicken", "🥡"}, {"general tso", "🥡"}, {"kung pao", "🥡"}, {"sweet and sour", "🥡"},
            {"butter chicken", "🍛"}, {"tikka masala", "🍛"}, {"chicken curry", "🍛"},
            {"garlic naan", "🫓"}, {"miso soup", "🍜"}, {"tonkotsu", "🍜"},

            // Mexican & Tex-Mex phrases
            {"burrito bowl", "🌯"}, {"crunchwrap", "🌮"}, {"carne asada", "🌮"}, {"chips and queso", "🧀"},
            {"chips and salsa", "🌮"}, {"chips and guac", "🥑"}, {"guacamole", "🥑"}, {"street taco", "🌮"},

            // Burgers, sandwiches, chicken & American phrases
            {"big mac", "🍔"}, {"quarter pounder", "🍔"}, {"baconator", "🍔"}, {"double cheeseburger", "🍔"},
            {"veggie burger", "🍔"}, {"turkey burger", "🍔"}, {"chicken sandwich", "🥪"}, {"grilled cheese", "🥪"},
            {"philly cheesesteak", "🥪"}, {"cheesesteak", "🥪"}, {"club sandwich", "🥪"},
            {"sub sandwich", "🥪"}, {"italian sub", "🥪"}, {"turkey sub", "🥪"}, {"chicken sub", "🥪"},
            {"meatball sub", "🥪"}, {"steak sub", "🥪"}, {"veggie sub", "🥪"}, {"club sub", "🥪"},
            {"chicken wrap", "🌯"}, {"turkey wrap", "🌯"}, {"caesar wrap", "🌯"}, {"breakfast wrap", "🌯"},
            {"pulled pork", "🍖"}, {"baby back", "🍖"}, {"fried chicken", "🍗"}, {"chicken wings", "🍗"},
            {"boneless wings", "🍗"}, {"chicken tenders", "🍗"}, {"chicken nuggets", "🍗"}, {"chicken strips", "🍗"},
            {"hot wings", "🍗"}, {"buffalo wings", "🍗"}, {"hot dog", "🌭"}, {"corn dog", "🌭"},
            {"chili dog", "🌭"}, {"french fries", "🍟"}, {"curly fries", "🍟"}, {"waffle fries", "🍟"},
            {"sweet potato fries", "🍟"}, {"cheese fries", "🍟"}, {"tater tots", "🍟"}, {"onion rings", "🧅"},
            {"mozzarella sticks", "🧀"}, {"mac and cheese", "🧀"}, {"mac & cheese", "🧀"},
            {"garlic bread", "🥖"}, {"breadsticks", "🥖"}, {"caesar salad", "🥗"}, {"cobb salad", "🥗"},
            {"greek salad", "🥗"}, {"acai bowl", "🥣"}, {"grain bowl", "🥗"}, {"clam chowder", "🍲"},
            {"tomato soup", "🍲"}, {"chicken noodle", "🍲"}, {"fish and chips", "🐟"}, {"shrimp scampi", "🍤"},
            {"lobster roll", "🦞"}, {"crab legs", "🦀"}, {"pepperoni pizza", "🍕"}, {"cheese pizza", "🍕"},
            {"deep dish", "🍕"}, {"flatbread pizza", "🍕"}, {"chicken alfredo", "🍝"}, {"spaghetti", "🍝"},
            {"fettuccine", "🍝"}, {"lasagna", "🍝"}, {"ravioli", "🍝"}, {"penne", "🍝"}, {"rigatoni", "🍝"},
            {"tortellini", "🍝"},
            {"dog food", "🐾"}, {"cat food", "🐾"}, {"cat litter", "🐾"}, {"pet food", "🐾"},
            {"flower bouquet", "💐"}, {"dozen roses", "💐"}
    };

    private static final String[][] FOOD_WORDS = {
            // Mains
            {"pizza", "🍕"}, {"calzone", "🍕"}, {"stromboli", "🍕"}, {"flatbread", "🍕"},
            {"taco", "🌮"}, {"tacos", "🌮"}, {"quesadilla", "🌮"}, {"nachos", "🌮"}, {"enchilada", "🌮"},
            {"fajita", "🌮"}, {"chalupa", "🌮"}, {"gordita", "🌮"}, {"taquito", "🌮"},
            {"burrito", "🌯"}, {"burritos", "🌯"}, {"gyro", "🌯"}, {"shawarma", "🌯"},
            {"falafel", "🧆"}, {"kebab", "🥙"}, {"pita", "🥙"},
            {"burger", "🍔"}, {"burgers", "🍔"}, {"cheeseburger", "🍔"}, {"whopper", "🍔"}, {"slider", "🍔"},
            {"sliders", "🍔"},
            {"fries", "🍟"}, {"tots", "🍟"},
            {"wings", "🍗"}, {"wing", "🍗"}, {"tenders", "🍗"}, {"nuggets", "🍗"}, {"drumstick", "🍗"},
            {"subs", "🥪"}, {"sandwich", "🥪"}, {"sandwiches", "🥪"}, {"hoagie", "🥪"},
            {"panini", "🥪"}, {"grinder", "🥪"}, {"blt", "🥪"}, {"reuben", "🥪"}, {"cubano", "🥪"},
            {"hotdog", "🌭"}, {"bratwurst", "🌭"}, {"sausage", "🌭"},
            {"sushi", "🍣"}, {"sashimi", "🍣"}, {"nigiri", "🍣"}, {"maki", "🍣"}, {"poke", "🍣"},
            {"hibachi", "🍱"}, {"bento", "🍱"}, {"teriyaki", "🍱"}, {"tempura", "🍤"},
            {"ramen", "🍜"}, {"pho", "🍜"}, {"udon", "🍜"}, {"noodle", "🍜"}, {"noodles", "🍜"},
            {"dumpling", "🥟"}, {"dumplings", "🥟"}, {"gyoza", "🥟"}, {"wonton", "🥟"}, {"bao", "🥟"},
            {"curry", "🍛"}, {"biryani", "🍛"}, {"tikka", "🍛"}, {"masala", "🍛"}, {"vindaloo", "🍛"},
            {"bibimbap", "🍚"}, {"rice", "🍚"}, {"risotto", "🍚"},
            {"pasta", "🍝"}, {"gnocchi", "🍝"}, {"ziti", "🍝"}, {"linguine", "🍝"}, {"macaroni", "🍝"},
            {"salad", "🥗"}, {"salads", "🥗"}, {"soup", "🍲"}, {"chili", "🍲"}, {"stew", "🍲"},
            {"steak", "🥩"}, {"ribeye", "🥩"}, {"sirloin", "🥩"}, {"filet", "🥩"}, {"brisket", "🥩"},
            {"bbq", "🍖"}, {"barbecue", "🍖"}, {"ribs", "🍖"}, {"pork", "🍖"},
            {"chicken", "🍗"}, {"rotisserie", "🍗"},
            {"shrimp", "🍤"}, {"lobster", "🦞"}, {"crab", "🦀"}, {"salmon", "🐟"}, {"tilapia", "🐟"},
            {"cod", "🐟"}, {"catfish", "🐟"}, {"oyster", "🦪"}, {"seafood", "🦞"},

            // Breakfast
            {"pancake", "🥞"}, {"pancakes", "🥞"}, {"waffle", "🧇"}, {"waffles", "🧇"},
            {"omelet", "🍳"}, {"omelette", "🍳"}, {"eggs", "🍳"}, {"egg", "🍳"}, {"bacon", "🥓"},
            {"bagel", "🥯"}, {"bagels", "🥯"}, {"croissant", "🥐"}, {"muffin", "🧁"},

            // Sweets & bakery
            {"donut", "🍩"}, {"donuts", "🍩"}, {"doughnut", "🍩"}, {"doughnuts", "🍩"}, {"churro", "🍩"},
            {"cookie", "🍪"}, {"cookies", "🍪"}, {"brownie", "🍫"}, {"brownies", "🍫"},
            {"cupcake", "🧁"}, {"cupcakes", "🧁"}, {"cake", "🍰"}, {"tiramisu", "🍰"}, {"cannoli", "🍰"},
            {"pie", "🥧"}, {"tart", "🥧"}, {"cobbler", "🥧"}, {"pastry", "🥐"}, {"macaron", "🍬"},
            {"pretzel", "🥨"}, {"popcorn", "🍿"},

            // Drinks
            {"coffee", "☕"}, {"latte", "☕"}, {"espresso", "☕"}, {"cappuccino", "☕"}, {"macchiato", "☕"},
            {"mocha", "☕"}, {"americano", "☕"}, {"frappuccino", "☕"}, {"cocoa", "☕"},
            {"boba", "🧋"}, {"matcha", "🍵"}, {"chai", "🍵"}, {"tea", "🍵"},
            {"smoothie", "🥤"}, {"shake", "🥤"}, {"slush", "🥤"}, {"slushie", "🥤"}, {"freeze", "🥤"},
            {"frappe", "🥤"}, {"lemonade", "🍋"},
            {"soda", "🥤"}, {"coke", "🥤"}, {"pepsi", "🥤"}, {"sprite", "🥤"}, {"fanta", "🥤"},
            {"gatorade", "🥤"}, {"juice", "🧃"}, {"horchata", "🥤"}, {"drink", "🥤"}, {"drinks", "🥤"},
            {"beverage", "🥤"}, {"water", "💧"},

            // Non-restaurant / specialty
            {"flowers", "💐"}, {"bouquet", "💐"}, {"roses", "💐"},
            {"medicine", "💊"}, {"pharmacy", "💊"}, {"rx", "💊"},
            {"grocery", "🛒"}, {"groceries", "🛒"}, {"produce", "🥬"}, {"milk", "🥛"}, {"bread", "🍞"}
    };

    /**
     * Store-name fallback icons (used ONLY when no specific food item matched).
     * Single-specialty shops map to their core category; broad multi-menu chains use neutral dining ({@code 🍽️});
     * convenience/gas/retail stores use a bag ({@code 🛍️}) so we never guess a specific food item they didn't order.
     */
    private static final String[][] STORE_CHAINS = {
            // Pizza specialty
            {"domino", "🍕"}, {"pizza hut", "🍕"}, {"papa john", "🍕"}, {"little caesars", "🍕"},
            {"marco's", "🍕"}, {"marcos", "🍕"}, {"blaze pizza", "🍕"}, {"mod pizza", "🍕"},
            {"papa murphy", "🍕"}, {"jet's pizza", "🍕"}, {"jets pizza", "🍕"}, {"donatos", "🍕"},
            {"larosa", "🍕"}, {"sbarro", "🍕"}, {"mellow mushroom", "🍕"}, {"round table", "🍕"},
            {"cicis", "🍕"}, {"hungry howie", "🍕"}, {"pizza", "🍕"},

            // Taco & burrito specialty
            {"taco bell", "🌮"}, {"del taco", "🌮"}, {"torchy", "🌮"}, {"velvet taco", "🌮"},
            {"taco john", "🌮"}, {"taco cabana", "🌮"}, {"fuzzy's taco", "🌮"}, {"taco", "🌮"},
            {"taqueria", "🌮"}, {"chipotle", "🌯"}, {"qdoba", "🌯"}, {"moe's southwest", "🌯"},
            {"moes southwest", "🌯"}, {"baja fresh", "🌯"}, {"freebirds", "🌯"}, {"rubio", "🌮"},

            // Burger-focused joints
            {"five guys", "🍔"}, {"in-n-out", "🍔"}, {"shake shack", "🍔"}, {"whataburger", "🍔"},
            {"smashburger", "🍔"}, {"habit burger", "🍔"}, {"fuddruckers", "🍔"}, {"burger", "🍔"},

            // Chicken & wing specialty
            {"chick-fil-a", "🍗"}, {"chick fil a", "🍗"}, {"popeyes", "🍗"}, {"kfc", "🍗"},
            {"raising cane", "🍗"}, {"zaxby", "🍗"}, {"wingstop", "🍗"}, {"buffalo wild wings", "🍗"},
            {"bojangles", "🍗"}, {"church's", "🍗"}, {"dave's hot chicken", "🍗"}, {"nando", "🍗"},
            {"slim chickens", "🍗"}, {"el pollo loco", "🍗"}, {"wings", "🍗"}, {"chicken", "🍗"},

            // Sub & sandwich specialty
            {"subway", "🥪"}, {"jersey mike", "🥪"}, {"jimmy john", "🥪"}, {"firehouse subs", "🥪"},
            {"dibella", "🥪"}, {"penn station", "🥪"}, {"potbelly", "🥪"}, {"which wich", "🥪"},
            {"mcalister", "🥪"}, {"jason's deli", "🥪"}, {"capriotti", "🥪"}, {"charleys", "🥪"},
            {"deli", "🥪"}, {"subs", "🥪"}, {"sandwich", "🥪"},

            // Coffee, boba, donut & bagel specialty
            {"starbucks", "☕"}, {"dutch bros", "☕"}, {"peet's", "☕"}, {"caribou", "☕"},
            {"biggby", "☕"}, {"scooter's", "☕"}, {"7 brew", "☕"}, {"philz", "☕"},
            {"blue bottle", "☕"}, {"coffee", "☕"}, {"espresso", "☕"},
            {"gong cha", "🧋"}, {"kung fu tea", "🧋"}, {"tiger sugar", "🧋"}, {"sharetea", "🧋"},
            {"ding tea", "🧋"}, {"boba", "🧋"},
            {"krispy kreme", "🍩"}, {"duck donuts", "🍩"}, {"shipley", "🍩"}, {"donut", "🍩"},
            {"einstein bros", "🥯"}, {"bruegger", "🥯"}, {"bagel", "🥯"},

            // Bakery, cookies, ice cream & smoothies
            {"crumbl", "🍪"}, {"insomnia cookies", "🍪"}, {"mrs. fields", "🍪"}, {"cookie", "🍪"},
            {"cinnabon", "🥐"}, {"nothing bundt", "🍰"}, {"cheesecake factory", "🍰"}, {"bakery", "🧁"},
            {"baskin-robbins", "🍦"}, {"baskin robbins", "🍦"}, {"cold stone", "🍦"},
            {"ben & jerry", "🍦"}, {"graeter", "🍦"}, {"jeni's", "🍦"}, {"rita's", "🍧"},
            {"bruster", "🍦"}, {"handel's", "🍦"}, {"ice cream", "🍦"}, {"gelato", "🍨"},
            {"jamba", "🥤"}, {"smoothie king", "🥤"}, {"tropical smoothie", "🥤"}, {"smoothie", "🥤"},

            // Asian & noodle specialty
            {"panda express", "🥡"}, {"p.f. chang", "🥡"}, {"pf chang", "🥡"}, {"pei wei", "🥡"},
            {"benihana", "🍣"}, {"kura", "🍣"}, {"sushi", "🍣"}, {"ramen", "🍜"}, {"pho", "🍜"},
            {"noodles & company", "🍜"}, {"noodles and company", "🍜"}, {"thai", "🍜"}, {"chinese", "🥡"},
            {"indian", "🍛"}, {"hibachi", "🍱"}, {"teriyaki", "🍱"}, {"korean", "🍜"}, {"vietnamese", "🍜"},
            {"dumpling", "🥟"}, {"wok", "🥡"},

            // Italian & pasta specialty
            {"olive garden", "🍝"}, {"fazoli", "🍝"}, {"carrabba", "🍝"}, {"maggiano", "🍝"},
            {"buca di beppo", "🍝"}, {"italian", "🍝"}, {"pasta", "🍝"},

            // Breakfast specialty
            {"ihop", "🥞"}, {"waffle house", "🧇"}, {"original pancake", "🥞"},

            // Steak, BBQ, seafood & salad specialty
            {"outback", "🥩"}, {"texas roadhouse", "🥩"}, {"longhorn", "🥩"}, {"ruth's chris", "🥩"},
            {"steakhouse", "🥩"},
            {"mission bbq", "🍖"}, {"dickey's", "🍖"}, {"famous dave", "🍖"}, {"city barbeque", "🍖"},
            {"bbq", "🍖"}, {"barbeque", "🍖"}, {"barbecue", "🍖"},
            {"red lobster", "🦞"}, {"long john silver", "🐟"}, {"captain d", "🐟"}, {"bonefish", "🐟"},
            {"joe's crab", "🦀"}, {"seafood", "🦞"},
            {"sweetgreen", "🥗"}, {"saladworks", "🥗"}, {"chopt", "🥗"}, {"crisp & green", "🥗"},
            {"portillo", "🌭"}, {"wienerschnitzel", "🌭"},

            // Broad multi-menu restaurants (neutral dining icon unless real item text specifies the food)
            {"mcdonald", "🍽️"}, {"burger king", "🍽️"}, {"wendy", "🍽️"}, {"culver", "🍽️"},
            {"sonic", "🍽️"}, {"red robin", "🍽️"}, {"steak 'n shake", "🍽️"}, {"steak n shake", "🍽️"},
            {"white castle", "🍽️"}, {"checkers", "🍽️"}, {"rally's", "🍽️"}, {"carl's jr", "🍽️"},
            {"hardee", "🍽️"}, {"jack in the box", "🍽️"}, {"freddy's", "🍽️"}, {"johnny rockets", "🍽️"},
            {"arby", "🍽️"}, {"schlotzsky", "🍽️"}, {"dunkin", "🍽️"}, {"tim hortons", "🍽️"},
            {"dairy queen", "🍽️"}, {"panera", "🍽️"}, {"cava", "🍽️"}, {"chuy", "🍽️"},
            {"on the border", "🍽️"}, {"mexican", "🍽️"}, {"denny", "🍽️"}, {"cracker barrel", "🍽️"},
            {"bob evans", "🍽️"}, {"first watch", "🍽️"}, {"snooze", "🍽️"}, {"perkins", "🍽️"},
            {"chili's", "🍽️"}, {"applebee", "🍽️"}, {"tgi fridays", "🍽️"}, {"yard house", "🍽️"},
            {"skyline chili", "🍽️"}, {"gold star chili", "🍽️"}, {"cafe", "🍽️"}, {"café", "🍽️"},

            // Grocery, convenience, pharmacy, retail, pets & flowers
            {"target", "🛒"}, {"walmart", "🛒"}, {"kroger", "🛒"}, {"aldi", "🛒"}, {"meijer", "🛒"},
            {"publix", "🛒"}, {"safeway", "🛒"}, {"albertsons", "🛒"}, {"trader joe", "🛒"},
            {"whole foods", "🛒"}, {"costco", "🛒"}, {"sam's club", "🛒"}, {"wegmans", "🛒"},
            {"h-e-b", "🛒"}, {"heb", "🛒"}, {"sprouts", "🛒"}, {"food lion", "🛒"}, {"giant eagle", "🛒"},
            {"hy-vee", "🛒"}, {"winn-dixie", "🛒"}, {"dashmart", "🛒"}, {"grocery", "🛒"}, {"market", "🛒"},
            {"cvs", "🛍️"}, {"walgreens", "🛍️"}, {"rite aid", "🛍️"}, {"pharmacy", "💊"},
            {"7-eleven", "🛍️"}, {"wawa", "🛍️"}, {"sheetz", "🛍️"}, {"speedway", "🛍️"},
            {"circle k", "🛍️"}, {"quiktrip", "🛍️"}, {"casey's", "🛍️"}, {"dollar general", "🛍️"},
            {"family dollar", "🛍️"}, {"five below", "🛍️"}, {"total wine", "🍷"}, {"liquor", "🍾"},
            {"petsmart", "🐾"}, {"petco", "🐾"}, {"pet supplies", "🐾"},
            {"florist", "💐"}, {"flowers", "💐"}, {"edible arrangements", "🍓"},
            {"best buy", "🛍️"}, {"sephora", "🛍️"}, {"ulta", "🛍️"}, {"lowe's", "🛍️"},
            {"home depot", "🛍️"}, {"autozone", "🛍️"}, {"staples", "🛍️"}, {"office depot", "🛍️"}
    };

    private static final String[] DRINK_HINTS = {
            "drink", "drinks", "soda", "coke", "pepsi", "sprite", "fanta", "lemonade", "shake",
            "milkshake", "smoothie", "slush", "slushie", "freeze", "baja blast", "frappe",
            "tea", "boba", "coffee", "latte", "espresso", "cappuccino", "macchiato", "mocha",
            "frappuccino", "cold brew", "juice", "horchata", "beverage", "fountain", "gatorade",
            "root beer", "dr pepper", "mountain dew"
    };

    private static final String[] DRINK_EMOJIS = {"☕", "🧋", "🍵", "🥤", "🧃", "💧", "🍋"};

    /**
     * One or two complementary emojis for this order: matched strictly from read food items when present, else from
     * an unambiguous store chain, else {@code 🛒} for Shop & Deliver or "" when unknown.
     */
    static String forOrder(List<String> foodItems, String storeName, boolean shopping) {
        return forOrderExcluding(foodItems, storeName, shopping, null, true);
    }

    /**
     * Picks one unused food/store emoji (or up to two when {@code allowPair} is true) while strictly avoiding every
     * emoji in {@code used}. Returns "" if every factually justified order emoji was already used in this conversation.
     */
    static String forOrderExcluding(List<String> foodItems, String storeName, boolean shopping,
                                    Set<String> used, boolean allowPair) {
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

    /**
     * Ordered list of factually justified order emojis:
     * 1) If real food items matched, ONLY those matched item emojis (never padded with a guessed store-chain emoji).
     * 2) Otherwise, the store's chain/category icon if recognized.
     * 3) Otherwise, {@code 🛒} for Shop & Deliver, or empty list (never assumes a restaurant plate for unknown stores).
     */
    static List<String> collectOrderEmojis(List<String> foodItems, String storeName, boolean shopping) {
        List<String> out = new ArrayList<>();
        if (foodItems != null) {
            for (String item : foodItems) {
                String match = matchFood(item);
                if (match != null && !out.contains(match)) out.add(match);
            }
        }
        if (!out.isEmpty()) return out;
        String store = matchStore(storeName);
        if (store != null) {
            out.add(store);
        } else if (shopping) {
            out.add("🛒");
        }
        return out;
    }

    /** Picks the first emoji from {@code candidates} that has not been used yet in this conversation, or "". */
    static String pickUnused(Set<String> used, String... candidates) {
        if (candidates == null) return "";
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isEmpty() && !isUsed(candidate, used)) {
                return candidate;
            }
        }
        return "";
    }

    /** Extracts every emoji cluster present in {@code text} (including variation selectors and ZWJ sequences). */
    static Set<String> extractEmojis(String text) {
        Set<String> found = new LinkedHashSet<>();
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

    static boolean isUsed(String emoji, Set<String> used) {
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

    /** Whether read food items explicitly contain a drink (never guessed from store name alone). */
    static boolean hasDrink(List<String> foodItems) {
        if (foodItems == null) return false;
        for (String item : foodItems) {
            if (containsAnyWordOrPhrase(normalize(item), DRINK_HINTS)) return true;
        }
        return false;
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
            if (matchesStoreToken(text, pair[0])) return pair[1];
        }
        return null;
    }

    /**
     * Whole-word/phrase matcher allowing brand possessive or plural endings ({@code 's} / {@code s}) so "mcdonald"
     * matches "McDonald's" and "McDonalds", while "deli" NEVER matches "delivery" or "delicious".
     */
    private static boolean matchesStoreToken(String text, String token) {
        int at = text.indexOf(token);
        while (at >= 0) {
            boolean leftOk = at == 0 || !Character.isLetterOrDigit(text.charAt(at - 1));
            int end = at + token.length();
            boolean rightOk = isStoreBoundary(text, end);
            if (leftOk && rightOk) return true;
            at = text.indexOf(token, at + 1);
        }
        return false;
    }

    private static boolean isStoreBoundary(String text, int end) {
        if (end >= text.length()) return true;
        char c = text.charAt(end);
        if (!Character.isLetterOrDigit(c)) {
            return true;
        }
        // Allow trailing plural 's' on a brand stem (e.g. "mcdonalds", "wendys", "dominos").
        if (c == 's' && (end + 1 == text.length() || !Character.isLetterOrDigit(text.charAt(end + 1)))) {
            return true;
        }
        return false;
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
