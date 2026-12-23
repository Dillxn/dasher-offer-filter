package com.local.dasherfilter;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Deterministic, offline food and store emoji intelligence for customer delivery messages. No network call and no
 * language model: normalizes accents/diacritics, supports singular/plural food matching, extracts multiple distinct
 * emojis from combo items via span-masked phrase-before-word matching, prioritizes read food items over store names,
 * and recognizes 250+ restaurant/grocery/retail chains plus local cuisine/venue keywords.
 */
final class FoodEmoji {
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");

    private FoodEmoji() {}

    /**
     * Multi-word phrases and signature menu items (checked first; matched spans are masked out so compound names like
     * "chicken sandwich", "orange chicken", or "chicken alfredo" never also emit a stray protein/fruit emoji).
     */
    private static final String[][] FOOD_PHRASES = {
            // Cold sweets, bakery & breakfast phrases
            {"ice cream", "🍦"}, {"frozen yogurt", "🍦"}, {"soft serve", "🍦"}, {"frozen custard", "🍦"},
            {"concrete mixer", "🍦"}, {"sonic blast", "🍦"}, {"mcflurry", "🍦"}, {"blizzard", "🍦"},
            {"frosty", "🍦"}, {"sundae", "🍨"}, {"gelato", "🍨"}, {"sorbet", "🍨"}, {"milkshake", "🥤"},
            {"chocolate chip cookie", "🍪"}, {"chocolate chip cookies", "🍪"}, {"sugar cookie", "🍪"},
            {"peanut butter cookie", "🍪"}, {"oatmeal cookie", "🍪"}, {"funnel cake", "🍩"},
            {"cinnamon roll", "🥐"}, {"cinnamon rolls", "🥐"}, {"cinnamon twists", "🍩"},
            {"cinnabon delights", "🍩"}, {"tres leches", "🍰"}, {"cheesecake", "🍰"},
            {"apple pie", "🥧"}, {"pumpkin pie", "🥧"}, {"pecan pie", "🥧"}, {"key lime pie", "🥧"},
            {"cherry pie", "🥧"}, {"pot pie", "🥧"}, {"french toast", "🥞"}, {"chicken and waffles", "🧇"},
            {"chicken & waffles", "🧇"}, {"hash brown", "🥔"}, {"hash browns", "🥔"},
            {"home fries", "🥔"}, {"mashed potatoes", "🥔"}, {"baked potato", "🥔"},
            {"breakfast burrito", "🌯"}, {"breakfast taco", "🌮"}, {"breakfast tacos", "🌮"},
            {"breakfast sandwich", "🥪"}, {"egg mcmuffin", "🍳"}, {"sausage mcmuffin", "🍳"},
            {"bacon egg and cheese", "🍳"}, {"bacon, egg, and cheese", "🍳"}, {"bacon egg & cheese", "🍳"},
            {"eggs benedict", "🍳"}, {"avocado toast", "🥑"}, {"biscuits and gravy", "🥐"},
            {"biscuits & gravy", "🥐"}, {"bagel sandwich", "🥯"}, {"croissant sandwich", "🥐"},
            {"acai bowl", "🥣"}, {"yogurt parfait", "🥣"}, {"fruit cup", "🍓"}, {"fruit bowl", "🍓"},

            // Drinks & coffee phrases (masked so "iced coffee" or "orange juice" never triggers stray words)
            {"bubble tea", "🧋"}, {"boba tea", "🧋"}, {"milk tea", "🧋"}, {"taro milk tea", "🧋"},
            {"brown sugar boba", "🧋"}, {"brown sugar milk tea", "🧋"}, {"thai iced tea", "🧋"},
            {"thai tea", "🧋"}, {"cold brew", "☕"}, {"iced coffee", "☕"}, {"iced latte", "☕"},
            {"iced americano", "☕"}, {"iced mocha", "☕"}, {"white mocha", "☕"}, {"caramel macchiato", "☕"},
            {"pumpkin spice", "☕"}, {"flat white", "☕"}, {"pour over", "☕"}, {"drip coffee", "☕"},
            {"hot chocolate", "☕"}, {"hot cocoa", "☕"}, {"chai latte", "☕"}, {"matcha latte", "🍵"},
            {"green tea", "🍵"}, {"iced tea", "🥤"}, {"sweet tea", "🥤"}, {"arnold palmer", "🥤"},
            {"cherry limeade", "🥤"}, {"root beer", "🥤"}, {"dr pepper", "🥤"}, {"dr. pepper", "🥤"},
            {"mountain dew", "🥤"}, {"mtn dew", "🥤"}, {"baja blast", "🥤"}, {"coca cola", "🥤"},
            {"coca-cola", "🥤"}, {"diet coke", "🥤"}, {"coke zero", "🥤"}, {"ginger ale", "🥤"},
            {"orange juice", "🧃"}, {"apple juice", "🧃"}, {"cranberry juice", "🧃"}, {"grape juice", "🧃"},
            {"fruit punch", "🥤"}, {"pink drink", "🥤"}, {"dragon drink", "🥤"}, {"agua fresca", "🥤"},
            {"mango lassi", "🥭"}, {"strawberry shake", "🥤"}, {"chocolate shake", "🥤"},
            {"vanilla shake", "🥤"}, {"oreo shake", "🥤"}, {"protein shake", "🥤"}, {"pina colada", "🥤"},
            {"energy drink", "🥤"}, {"red bull", "🥤"}, {"sparkling water", "💧"}, {"la croix", "💧"},
            {"topo chico", "💧"}, {"bottled water", "💧"}, {"apple cider", "🍎"},
            {"chocolate milk", "🥛"}, {"oat milk", "🥛"}, {"almond milk", "🥛"}, {"soy milk", "🥛"},
            {"white claw", "🥫"},

            // Asian, Indian & Middle Eastern phrases
            {"pad thai", "🍜"}, {"pad see ew", "🍜"}, {"drunken noodles", "🍜"}, {"lo mein", "🍜"},
            {"chow mein", "🍜"}, {"dan dan", "🍜"}, {"miso soup", "🍜"}, {"tonkotsu", "🍜"},
            {"tom yum", "🍜"}, {"tom kha", "🍜"}, {"bun bo hue", "🍜"}, {"yaki udon", "🍜"},
            {"fried rice", "🍚"}, {"white rice", "🍚"}, {"brown rice", "🍚"}, {"steamed rice", "🍚"},
            {"jasmine rice", "🍚"}, {"rice bowl", "🍚"}, {"mango sticky rice", "🥭"}, {"noodle bowl", "🍜"},
            {"sushi roll", "🍣"}, {"california roll", "🍣"}, {"spicy tuna", "🍣"}, {"dragon roll", "🍣"},
            {"rainbow roll", "🍣"}, {"salmon roll", "🍣"}, {"philadelphia roll", "🍣"}, {"tempura roll", "🍣"},
            {"spider roll", "🍣"}, {"poke bowl", "🍣"}, {"dim sum", "🥟"}, {"soup dumpling", "🥟"},
            {"soup dumplings", "🥟"}, {"xiao long bao", "🥟"}, {"spring roll", "🥟"}, {"spring rolls", "🥟"},
            {"summer roll", "🥟"}, {"summer rolls", "🥟"}, {"egg roll", "🥟"}, {"egg rolls", "🥟"},
            {"crab rangoon", "🥟"}, {"scallion pancake", "🥟"}, {"orange chicken", "🥡"},
            {"general tso", "🥡"}, {"kung pao", "🥡"}, {"sesame chicken", "🥡"}, {"sweet and sour", "🥡"},
            {"sweet & sour", "🥡"}, {"mongolian beef", "🥡"}, {"beef and broccoli", "🥡"},
            {"beef & broccoli", "🥡"}, {"mapo tofu", "🥡"}, {"hot pot", "🍲"}, {"korean fried chicken", "🍗"},
            {"chicken katsu", "🍱"}, {"pork katsu", "🍱"}, {"chicken teriyaki", "🍱"}, {"beef teriyaki", "🍱"},
            {"butter chicken", "🍛"}, {"tikka masala", "🍛"}, {"chicken curry", "🍛"}, {"lamb curry", "🍛"},
            {"chana masala", "🍛"}, {"rogan josh", "🍛"}, {"palak paneer", "🍛"}, {"saag paneer", "🍛"},
            {"garlic naan", "🫓"}, {"cheese naan", "🫓"}, {"banh mi", "🥖"}, {"pita bowl", "🥙"},
            {"gyro bowl", "🥙"}, {"falafel bowl", "🧆"}, {"baba ganoush", "🥙"},

            // Mexican, Latin & Caribbean phrases
            {"burrito bowl", "🌯"}, {"crunchwrap", "🌮"}, {"cheesy gordita", "🌮"}, {"doritos locos", "🌮"},
            {"mexican pizza", "🌮"}, {"street taco", "🌮"}, {"street tacos", "🌮"}, {"fish taco", "🌮"},
            {"fish tacos", "🌮"}, {"birria taco", "🌮"}, {"birria tacos", "🌮"}, {"carne asada", "🌮"},
            {"al pastor", "🌮"}, {"pollo asado", "🌮"}, {"chips and queso", "🧀"}, {"chips & queso", "🧀"},
            {"chips and salsa", "🌮"}, {"chips & salsa", "🌮"}, {"chips and guac", "🥑"}, {"chips & guac", "🥑"},
            {"pico de gallo", "🍅"}, {"street corn", "🌽"}, {"chile relleno", "🌶️"}, {"rice and beans", "🍚"},
            {"rice & beans", "🍚"}, {"jerk chicken", "🍗"},

            // Pizza & Italian phrases
            {"pepperoni pizza", "🍕"}, {"cheese pizza", "🍕"}, {"margherita pizza", "🍕"},
            {"hawaiian pizza", "🍕"}, {"meat lovers", "🍕"}, {"supreme pizza", "🍕"}, {"bbq chicken pizza", "🍕"},
            {"stuffed crust", "🍕"}, {"thin crust", "🍕"}, {"pan pizza", "🍕"}, {"deep dish", "🍕"},
            {"flatbread pizza", "🍕"}, {"pizza slice", "🍕"}, {"crazy bread", "🥖"}, {"cheesy bread", "🥖"},
            {"garlic bread", "🥖"}, {"garlic knots", "🥖"}, {"breadsticks", "🥖"},
            {"chicken alfredo", "🍝"}, {"chicken parm", "🍝"}, {"chicken parmigiana", "🍝"},
            {"eggplant parm", "🍝"}, {"mac and cheese", "🧀"}, {"mac & cheese", "🧀"},
            {"mozzarella sticks", "🧀"}, {"mozza sticks", "🧀"},

            // Burgers, sandwiches, chicken, BBQ & American phrases
            {"big mac", "🍔"}, {"quarter pounder", "🍔"}, {"double-double", "🍔"}, {"double double", "🍔"},
            {"baconator", "🍔"}, {"shackburger", "🍔"}, {"butterburger", "🍔"}, {"impossible whopper", "🍔"},
            {"double cheeseburger", "🍔"}, {"bacon cheeseburger", "🍔"}, {"veggie burger", "🍔"},
            {"turkey burger", "🍔"}, {"patty melt", "🍔"}, {"dave's single", "🍔"}, {"dave's double", "🍔"},
            {"jr bacon", "🍔"}, {"happy meal", "🍔"}, {"biggie bag", "🍔"},
            {"chicken sandwich", "🥪"}, {"mcchicken", "🥪"}, {"filet-o-fish", "🐟"}, {"filet o fish", "🐟"},
            {"grilled cheese", "🥪"}, {"philly cheesesteak", "🥪"}, {"cheesesteak", "🥪"},
            {"club sandwich", "🥪"}, {"turkey sandwich", "🥪"}, {"ham sandwich", "🥪"},
            {"roast beef", "🥪"}, {"french dip", "🥪"}, {"tuna melt", "🥪"}, {"monte cristo", "🥪"},
            {"po' boy", "🥪"}, {"po boy", "🥪"}, {"poboy", "🥪"},
            {"sub sandwich", "🥪"}, {"italian sub", "🥪"}, {"turkey sub", "🥪"}, {"chicken sub", "🥪"},
            {"meatball sub", "🥪"}, {"steak sub", "🥪"}, {"veggie sub", "🥪"}, {"club sub", "🥪"},
            {"chicken wrap", "🌯"}, {"turkey wrap", "🌯"}, {"caesar wrap", "🌯"}, {"breakfast wrap", "🌯"},
            {"lettuce wrap", "🥬"}, {"lettuce wraps", "🥬"},
            {"pulled pork", "🍖"}, {"baby back", "🍖"}, {"spare ribs", "🍖"}, {"beef brisket", "🥩"},
            {"fried chicken", "🍗"}, {"popcorn chicken", "🍗"}, {"nashville hot", "🍗"},
            {"chicken wings", "🍗"}, {"boneless wings", "🍗"}, {"bone-in wings", "🍗"},
            {"buffalo wings", "🍗"}, {"hot wings", "🍗"}, {"lemon pepper", "🍗"}, {"garlic parmesan", "🍗"},
            {"chicken tenders", "🍗"}, {"chicken nuggets", "🍗"}, {"chicken strips", "🍗"},
            {"chicken fries", "🍗"}, {"mcnuggets", "🍗"}, {"box combo", "🍗"}, {"caniac", "🍗"},
            {"hot dog", "🌭"}, {"corn dog", "🌭"}, {"chili dog", "🌭"},
            {"french fries", "🍟"}, {"curly fries", "🍟"}, {"waffle fries", "🍟"},
            {"sweet potato fries", "🍟"}, {"cheese fries", "🍟"}, {"loaded fries", "🍟"},
            {"animal style", "🍟"}, {"tater tots", "🍟"}, {"onion rings", "🧅"},
            {"jalapeno poppers", "🌶️"}, {"pretzel bites", "🥨"},
            {"caesar salad", "🥗"}, {"cobb salad", "🥗"}, {"greek salad", "🥗"}, {"house salad", "🥗"},
            {"grain bowl", "🥗"}, {"power bowl", "🥗"}, {"harvest bowl", "🥗"}, {"protein bowl", "🥗"},
            {"clam chowder", "🍲"}, {"tomato soup", "🍲"}, {"chicken noodle", "🍲"},
            {"broccoli cheddar", "🍲"}, {"french onion", "🍲"}, {"famous bowl", "🍲"},
            {"fish and chips", "🐟"}, {"fish & chips", "🐟"}, {"shrimp scampi", "🍤"},
            {"coconut shrimp", "🍤"}, {"lobster roll", "🦞"}, {"crab legs", "🦀"}, {"crab cake", "🦀"},
            {"peanut butter", "🥜"},

            // Pets, flowers & everyday Shop & Deliver phrases
            {"dog food", "🐾"}, {"cat food", "🐾"}, {"cat litter", "🐾"}, {"pet food", "🐾"},
            {"dog treats", "🐾"}, {"cat treats", "🐾"},
            {"flower bouquet", "💐"}, {"dozen roses", "💐"},
            {"paper towels", "🧻"}, {"toilet paper", "🧻"}, {"bath tissue", "🧻"},
            {"laundry detergent", "🧴"}, {"dish soap", "🧴"}, {"hand soap", "🧴"}, {"body wash", "🧴"},
            {"baby formula", "🍼"}, {"baby wipes", "🍼"}
    };

    /** Single-word food, drink, produce, dessert, alcohol, and grocery stems (automatic singular/plural matching). */
    private static final String[][] FOOD_WORDS = {
            // Pizza & Italian
            {"pizza", "🍕"}, {"calzone", "🍕"}, {"stromboli", "🍕"}, {"flatbread", "🍕"},
            {"spaghetti", "🍝"}, {"fettuccine", "🍝"}, {"lasagna", "🍝"}, {"ravioli", "🍝"},
            {"penne", "🍝"}, {"rigatoni", "🍝"}, {"tortellini", "🍝"}, {"pasta", "🍝"},
            {"gnocchi", "🍝"}, {"ziti", "🍝"}, {"linguine", "🍝"}, {"macaroni", "🍝"},
            {"bolognese", "🍝"}, {"carbonara", "🍝"}, {"pesto", "🍝"}, {"alfredo", "🍝"},
            {"bruschetta", "🥖"}, {"focaccia", "🥖"}, {"ciabatta", "🥖"}, {"baguette", "🥖"},

            // Mexican, Latin & Caribbean
            {"taco", "🌮"}, {"quesadilla", "🌮"}, {"nacho", "🌮"}, {"enchilada", "🌮"},
            {"fajita", "🌮"}, {"chalupa", "🌮"}, {"gordita", "🌮"}, {"taquito", "🌮"},
            {"tostada", "🌮"}, {"flauta", "🌮"}, {"birria", "🌮"}, {"carnitas", "🌮"},
            {"barbacoa", "🌮"}, {"queso", "🧀"}, {"salsa", "🌮"}, {"guacamole", "🥑"},
            {"guac", "🥑"}, {"burrito", "🌯"}, {"chimichanga", "🌯"}, {"quesarito", "🌯"},
            {"tamale", "🫔"}, {"empanada", "🥟"}, {"arepa", "🫓"}, {"pupusa", "🫓"},
            {"elote", "🌽"}, {"chorizo", "🌭"}, {"plantain", "🍌"}, {"tostones", "🍌"},

            // Mediterranean & Middle Eastern
            {"gyro", "🌯"}, {"shawarma", "🌯"}, {"falafel", "🧆"}, {"kebab", "🥙"},
            {"kabob", "🥙"}, {"souvlaki", "🥙"}, {"pita", "🥙"}, {"hummus", "🥙"},
            {"tzatziki", "🥙"}, {"tabbouleh", "🥗"}, {"kofta", "🥙"}, {"baklava", "🍯"},

            // Burgers, fries, chicken, sandwiches, BBQ, seafood
            {"burger", "🍔"}, {"cheeseburger", "🍔"}, {"whopper", "🍔"}, {"slider", "🍔"},
            {"fries", "🍟"}, {"tot", "🍟"},
            {"wing", "🍗"}, {"tender", "🍗"}, {"nugget", "🍗"}, {"drumstick", "🍗"},
            {"chicken", "🍗"}, {"rotisserie", "🍗"},
            {"sub", "🥪"}, {"sandwich", "🥪"}, {"hoagie", "🥪"}, {"panini", "🥪"},
            {"grinder", "🥪"}, {"blt", "🥪"}, {"reuben", "🥪"}, {"cubano", "🥪"},
            {"pastrami", "🥪"}, {"wrap", "🌯"},
            {"hotdog", "🌭"}, {"bratwurst", "🌭"}, {"sausage", "🌭"},
            {"steak", "🥩"}, {"ribeye", "🥩"}, {"sirloin", "🥩"}, {"filet", "🥩"},
            {"brisket", "🥩"}, {"porterhouse", "🥩"}, {"t-bone", "🥩"},
            {"bbq", "🍖"}, {"barbecue", "🍖"}, {"barbeque", "🍖"}, {"rib", "🍖"}, {"pork", "🍖"},
            {"shrimp", "🍤"}, {"prawn", "🍤"}, {"tempura", "🍤"}, {"lobster", "🦞"},
            {"crab", "🦀"}, {"crawfish", "🦞"}, {"salmon", "🐟"}, {"tuna", "🐟"},
            {"tilapia", "🐟"}, {"cod", "🐟"}, {"catfish", "🐟"}, {"halibut", "🐟"},
            {"ceviche", "🐟"}, {"oyster", "🦪"}, {"clam", "🦪"}, {"mussel", "🦪"},
            {"scallop", "🦪"}, {"calamari", "🦑"}, {"seafood", "🦞"},

            // Asian & Indian
            {"sushi", "🍣"}, {"sashimi", "🍣"}, {"nigiri", "🍣"}, {"maki", "🍣"},
            {"poke", "🍣"}, {"kimbap", "🍣"}, {"onigiri", "🍙"},
            {"hibachi", "🍱"}, {"bento", "🍱"}, {"teriyaki", "🍱"}, {"katsu", "🍱"},
            {"karaage", "🍗"}, {"yakitori", "🍢"}, {"takoyaki", "🐙"},
            {"ramen", "🍜"}, {"pho", "🍜"}, {"udon", "🍜"}, {"soba", "🍜"},
            {"yakisoba", "🍜"}, {"noodle", "🍜"}, {"vermicelli", "🍜"}, {"japchae", "🍜"},
            {"dumpling", "🥟"}, {"gyoza", "🥟"}, {"wonton", "🥟"}, {"bao", "🥟"},
            {"potsticker", "🥟"}, {"samosa", "🥟"}, {"momo", "🥟"},
            {"curry", "🍛"}, {"biryani", "🍛"}, {"tikka", "🍛"}, {"masala", "🍛"},
            {"vindaloo", "🍛"}, {"korma", "🍛"}, {"tandoori", "🍛"}, {"paneer", "🍛"},
            {"panang", "🍛"}, {"massaman", "🍛"}, {"dal", "🍛"}, {"naan", "🫓"},
            {"roti", "🫓"}, {"paratha", "🫓"},
            {"bibimbap", "🍚"}, {"bulgogi", "🥩"}, {"galbi", "🍖"}, {"kalbi", "🍖"},
            {"kimchi", "🥬"}, {"tteokbokki", "🌶️"}, {"edamame", "🫛"},
            {"rice", "🍚"}, {"risotto", "🍚"}, {"congee", "🥣"},

            // Salads & soups
            {"salad", "🥗"}, {"coleslaw", "🥗"}, {"soup", "🍲"}, {"chili", "🍲"},
            {"stew", "🍲"}, {"gumbo", "🍲"}, {"jambalaya", "🍲"}, {"chowder", "🍲"},
            {"bisque", "🍲"}, {"pozole", "🍲"}, {"menudo", "🍲"}, {"minestrone", "🍲"},

            // Breakfast
            {"pancake", "🥞"}, {"crepe", "🥞"}, {"waffle", "🧇"},
            {"omelet", "🍳"}, {"omelette", "🍳"}, {"egg", "🍳"}, {"frittata", "🍳"},
            {"shakshuka", "🍳"}, {"bacon", "🥓"}, {"mcgriddle", "🥞"}, {"mcmuffin", "🍳"},
            {"bagel", "🥯"}, {"croissant", "🥐"}, {"biscuit", "🥐"}, {"scone", "🥐"},
            {"muffin", "🧁"}, {"oatmeal", "🥣"}, {"granola", "🥣"}, {"yogurt", "🥣"},
            {"parfait", "🥣"}, {"cereal", "🥣"}, {"grits", "🥣"}, {"acai", "🥣"},

            // Sweets, bakery & snacks
            {"donut", "🍩"}, {"doughnut", "🍩"}, {"churro", "🍩"}, {"beignet", "🍩"},
            {"cookie", "🍪"}, {"brownie", "🍫"}, {"blondie", "🍪"}, {"chocolate", "🍫"},
            {"cupcake", "🧁"}, {"cake", "🍰"}, {"tiramisu", "🍰"}, {"cannoli", "🍰"},
            {"eclair", "🍰"}, {"flan", "🍮"}, {"pudding", "🍮"}, {"custard", "🍮"},
            {"pie", "🥧"}, {"tart", "🥧"}, {"cobbler", "🥧"}, {"quiche", "🥧"},
            {"pastry", "🥐"}, {"danish", "🥐"}, {"macaron", "🍬"}, {"candy", "🍬"},
            {"gummy", "🍬"}, {"lollipop", "🍭"}, {"pretzel", "🥨"}, {"popcorn", "🍿"},
            {"doritos", "🍿"}, {"cheetos", "🍿"}, {"takis", "🍿"}, {"pringles", "🍿"},
            {"chip", "🥔"}, {"cracker", "🍪"},

            // Drinks, coffee, tea & alcohol
            {"coffee", "☕"}, {"latte", "☕"}, {"espresso", "☕"}, {"cappuccino", "☕"},
            {"macchiato", "☕"}, {"mocha", "☕"}, {"americano", "☕"}, {"frappuccino", "☕"},
            {"cortado", "☕"}, {"cafecito", "☕"}, {"cocoa", "☕"},
            {"boba", "🧋"}, {"matcha", "🍵"}, {"chai", "🍵"}, {"tea", "🍵"},
            {"smoothie", "🥤"}, {"shake", "🥤"}, {"slush", "🥤"}, {"slushie", "🥤"},
            {"slurpee", "🥤"}, {"icee", "🥤"}, {"freeze", "🥤"}, {"frappe", "🥤"},
            {"frapp", "🥤"}, {"refresher", "🥤"}, {"limeade", "🥤"}, {"lemonade", "🍋"},
            {"soda", "🥤"}, {"coke", "🥤"}, {"pepsi", "🥤"}, {"sprite", "🥤"},
            {"fanta", "🥤"}, {"gatorade", "🥤"}, {"powerade", "🥤"}, {"bodyarmor", "🥤"},
            {"monster", "🥤"}, {"celsius", "🥤"}, {"jarritos", "🥤"}, {"kombucha", "🥤"},
            {"horchata", "🥤"}, {"juice", "🧃"}, {"drink", "🥤"}, {"beverage", "🥤"},
            {"water", "💧"}, {"milk", "🥛"}, {"ice", "🧊"},
            {"beer", "🍺"}, {"ipa", "🍺"}, {"lager", "🍺"}, {"ale", "🍺"},
            {"wine", "🍷"}, {"cabernet", "🍷"}, {"chardonnay", "🍷"}, {"merlot", "🍷"},
            {"pinot", "🍷"}, {"prosecco", "🥂"}, {"champagne", "🥂"}, {"seltzer", "🥫"},
            {"whiskey", "🥃"}, {"bourbon", "🥃"}, {"tequila", "🥃"}, {"vodka", "🥃"},

            // Produce & grocery staples
            {"strawberry", "🍓"}, {"blueberry", "🫐"}, {"banana", "🍌"}, {"apple", "🍎"},
            {"orange", "🍊"}, {"grape", "🍇"}, {"watermelon", "🍉"}, {"mango", "🥭"},
            {"pineapple", "🍍"}, {"peach", "🍑"}, {"cherry", "🍒"}, {"lemon", "🍋"},
            {"lime", "🍋"}, {"avocado", "🥑"}, {"tomato", "🍅"}, {"potato", "🥔"},
            {"carrot", "🥕"}, {"broccoli", "🥦"}, {"corn", "🌽"}, {"jalapeno", "🌶️"},
            {"mushroom", "🍄"}, {"cucumber", "🥒"}, {"lettuce", "🥬"}, {"spinach", "🥬"},
            {"kale", "🥬"}, {"produce", "🥬"}, {"onion", "🧅"}, {"garlic", "🧄"},
            {"cheese", "🧀"}, {"butter", "🧈"}, {"bread", "🍞"}, {"sourdough", "🍞"},
            {"honey", "🍯"}, {"peanut", "🥜"}, {"almond", "🥜"},

            // Non-food Shop & Deliver items
            {"flower", "💐"}, {"bouquet", "💐"}, {"rose", "💐"},
            {"medicine", "💊"}, {"pharmacy", "💊"}, {"rx", "💊"}, {"vitamin", "💊"},
            {"shampoo", "🧴"}, {"conditioner", "🧴"}, {"lotion", "🧴"}, {"soap", "🧴"},
            {"detergent", "🧴"}, {"diaper", "🍼"}, {"tissue", "🧻"},
            {"battery", "🔋"}, {"charger", "🔋"}, {"candle", "🕯️"}, {"balloon", "🎈"},
            {"grocery", "🛒"}
    };

    /**
     * Store-name fallback icons (used ONLY when no specific food item matched).
     * Recognizes 250+ US chains plus local cuisine/venue words so every recognizable order gets a crisp, fitting icon.
     */
    private static final String[][] STORE_CHAINS = {
            // Pizza specialty
            {"domino", "🍕"}, {"pizza hut", "🍕"}, {"papa john", "🍕"}, {"little caesars", "🍕"},
            {"marco's", "🍕"}, {"marcos", "🍕"}, {"blaze pizza", "🍕"}, {"mod pizza", "🍕"},
            {"papa murphy", "🍕"}, {"jet's pizza", "🍕"}, {"jets pizza", "🍕"}, {"donatos", "🍕"},
            {"larosa", "🍕"}, {"sbarro", "🍕"}, {"mellow mushroom", "🍕"}, {"round table", "🍕"},
            {"cicis", "🍕"}, {"hungry howie", "🍕"}, {"california pizza kitchen", "🍕"}, {"cpk", "🍕"},
            {"giordano", "🍕"}, {"lou malnati", "🍕"}, {"grimaldi", "🍕"}, {"bertucci", "🍕"},
            {"uno pizzeria", "🍕"}, {"mountain mike", "🍕"}, {"toppers pizza", "🍕"}, {"ledo pizza", "🍕"},
            {"anthony's coal", "🍕"}, {"pizzeria", "🍕"}, {"pizza", "🍕"},

            // Taco, burrito & Mexican specialty
            {"taco bell", "🌮"}, {"del taco", "🌮"}, {"torchy", "🌮"}, {"velvet taco", "🌮"},
            {"taco john", "🌮"}, {"taco cabana", "🌮"}, {"fuzzy's taco", "🌮"}, {"rusty taco", "🌮"},
            {"chronic tacos", "🌮"}, {"tijuana flats", "🌮"}, {"wahoo's", "🌮"}, {"chuy", "🌮"},
            {"on the border", "🌮"}, {"uncle julio", "🌮"}, {"rubio", "🌮"},
            {"taqueria", "🌮"}, {"cantina", "🌮"}, {"taco", "🌮"},
            {"chipotle", "🌯"}, {"qdoba", "🌯"}, {"moe's southwest", "🌯"}, {"moes southwest", "🌯"},
            {"baja fresh", "🌯"}, {"freebirds", "🌯"}, {"cafe rio", "🌯"}, {"costa vida", "🌯"},
            {"dos toros", "🌯"}, {"pancheros", "🌯"}, {"california tortilla", "🌯"}, {"burrito", "🌯"},
            {"pupuseria", "🫓"}, {"empanada", "🥟"}, {"arepa", "🫓"}, {"mexican", "🌮"},

            // Burger joints & fast-food burger chains
            {"mcdonald", "🍔"}, {"burger king", "🍔"}, {"wendy", "🍔"}, {"five guys", "🍔"},
            {"in-n-out", "🍔"}, {"in n out", "🍔"}, {"shake shack", "🍔"}, {"whataburger", "🍔"},
            {"culver", "🍔"}, {"smashburger", "🍔"}, {"habit burger", "🍔"}, {"fuddruckers", "🍔"},
            {"sonic", "🍔"}, {"red robin", "🍔"}, {"steak 'n shake", "🍔"}, {"steak n shake", "🍔"},
            {"white castle", "🍔"}, {"krystal", "🍔"}, {"cook out", "🍔"}, {"checkers", "🍔"},
            {"rally's", "🍔"}, {"carl's jr", "🍔"}, {"hardee", "🍔"}, {"jack in the box", "🍔"},
            {"freddy's", "🍔"}, {"johnny rockets", "🍔"}, {"fatburger", "🍔"}, {"wahlburgers", "🍔"},
            {"burgerfi", "🍔"}, {"mooyah", "🍔"}, {"burger", "🍔"},

            // Chicken & wing specialty
            {"chick-fil-a", "🍗"}, {"chick fil a", "🍗"}, {"popeyes", "🍗"}, {"kfc", "🍗"},
            {"raising cane", "🍗"}, {"zaxby", "🍗"}, {"wingstop", "🍗"}, {"buffalo wild wings", "🍗"},
            {"buffalo wings", "🍗"}, {"wing zone", "🍗"}, {"bojangles", "🍗"}, {"church's", "🍗"},
            {"dave's hot chicken", "🍗"}, {"hangry joe", "🍗"}, {"nando", "🍗"}, {"slim chickens", "🍗"},
            {"el pollo loco", "🍗"}, {"pollo tropical", "🍗"}, {"bonchon", "🍗"}, {"bb.q chicken", "🍗"},
            {"golden chick", "🍗"}, {"bush's chicken", "🍗"}, {"pdq", "🍗"}, {"huey magoo", "🍗"},
            {"boston market", "🍗"}, {"hooters", "🍗"}, {"wing", "🍗"}, {"wings", "🍗"}, {"chicken", "🍗"},

            // Sub, deli & sandwich specialty
            {"subway", "🥪"}, {"jersey mike", "🥪"}, {"jimmy john", "🥪"}, {"firehouse subs", "🥪"},
            {"firehouse", "🥪"}, {"dibella", "🥪"}, {"penn station", "🥪"}, {"potbelly", "🥪"},
            {"which wich", "🥪"}, {"mcalister", "🥪"}, {"jason's deli", "🥪"}, {"capriotti", "🥪"},
            {"charleys", "🥪"}, {"arby", "🥪"}, {"schlotzsky", "🥪"}, {"quiznos", "🥪"},
            {"blimpie", "🥪"}, {"cousins subs", "🥪"}, {"erbert", "🥪"}, {"primo hoagies", "🥪"},
            {"snarf's", "🥪"}, {"ike's", "🥪"}, {"mendocino farms", "🥪"}, {"newk's", "🥪"},
            {"pret a manger", "🥪"}, {"delicatessen", "🥪"}, {"deli", "🥪"}, {"subs", "🥪"},
            {"sandwich", "🥪"}, {"hoagie", "🥪"},

            // Bakery-cafe, bread, coffee, boba, donut & bagel specialty
            {"panera", "🥖"}, {"au bon pain", "🥖"}, {"la madeleine", "🥐"}, {"paris baguette", "🥐"},
            {"tous les jours", "🥐"}, {"85c", "🥐"}, {"corner bakery", "🥐"}, {"patisserie", "🥐"},
            {"boulangerie", "🥖"},
            {"starbucks", "☕"}, {"dunkin", "☕"}, {"dutch bros", "☕"}, {"tim hortons", "☕"},
            {"peet's", "☕"}, {"caribou", "☕"}, {"biggby", "☕"}, {"scooter's", "☕"},
            {"7 brew", "☕"}, {"philz", "☕"}, {"blue bottle", "☕"}, {"black rock coffee", "☕"},
            {"human bean", "☕"}, {"la colombe", "☕"}, {"intelligentsia", "☕"}, {"gregorys coffee", "☕"},
            {"blank street", "☕"}, {"roasters", "☕"}, {"roastery", "☕"}, {"coffee", "☕"},
            {"espresso", "☕"}, {"cafe", "☕"},
            {"gong cha", "🧋"}, {"kung fu tea", "🧋"}, {"tiger sugar", "🧋"}, {"sharetea", "🧋"},
            {"ding tea", "🧋"}, {"happy lemon", "🧋"}, {"yi fang", "🧋"}, {"feng cha", "🧋"},
            {"boba", "🧋"}, {"tea house", "🍵"},
            {"krispy kreme", "🍩"}, {"duck donuts", "🍩"}, {"shipley", "🍩"}, {"voodoo doughnut", "🍩"},
            {"stan's donuts", "🍩"}, {"randy's donuts", "🍩"}, {"donut", "🍩"}, {"doughnut", "🍩"},
            {"einstein bros", "🥯"}, {"bruegger", "🥯"}, {"noah's bagels", "🥯"}, {"manhattan bagel", "🥯"},
            {"bagel", "🥯"},

            // Cookies, pretzels, cakes, ice cream, froyo & smoothies
            {"crumbl", "🍪"}, {"insomnia cookies", "🍪"}, {"mrs. fields", "🍪"}, {"great american cookies", "🍪"},
            {"tiff's treats", "🍪"}, {"tiffs treats", "🍪"}, {"levain", "🍪"}, {"cookie", "🍪"},
            {"auntie anne", "🥨"}, {"wetzel's pretzels", "🥨"}, {"pretzel", "🥨"},
            {"cinnabon", "🥐"}, {"nothing bundt", "🍰"}, {"cheesecake factory", "🍰"},
            {"sprinkles", "🧁"}, {"georgetown cupcake", "🧁"}, {"cupcake", "🧁"}, {"bakery", "🧁"},
            {"dairy queen", "🍦"}, {"baskin-robbins", "🍦"}, {"baskin robbins", "🍦"}, {"cold stone", "🍦"},
            {"ben & jerry", "🍦"}, {"graeter", "🍦"}, {"jeni's", "🍦"}, {"bruster", "🍦"},
            {"handel's", "🍦"}, {"marble slab", "🍦"}, {"andy's frozen", "🍦"}, {"carvel", "🍦"},
            {"haagen-dazs", "🍦"}, {"haagen dazs", "🍦"}, {"salt & straw", "🍦"}, {"van leeuwen", "🍦"},
            {"kilwins", "🍦"}, {"menchie", "🍦"}, {"pinkberry", "🍦"}, {"sweetfrog", "🍦"},
            {"yogurtland", "🍦"}, {"tcby", "🍦"}, {"rita's", "🍧"}, {"creamery", "🍦"},
            {"froyo", "🍦"}, {"ice cream", "🍦"}, {"gelato", "🍨"},
            {"jamba", "🥤"}, {"smoothie king", "🥤"}, {"tropical smoothie", "🥤"}, {"nekter", "🥤"},
            {"robeks", "🥤"}, {"clean juice", "🥤"}, {"pressed juicery", "🧃"}, {"joe & the juice", "🧃"},
            {"orange julius", "🥤"}, {"playa bowls", "🥣"}, {"rush bowls", "🥣"}, {"smoothie", "🥤"},
            {"juice bar", "🧃"},

            // Mediterranean, Middle Eastern & halal specialty
            {"cava", "🥙"}, {"halal guys", "🥙"}, {"zoe's kitchen", "🥙"}, {"taziki", "🥙"},
            {"naf naf", "🥙"}, {"pita pit", "🥙"}, {"garbanzo", "🥙"}, {"mediterranean", "🥙"},
            {"falafel", "🧆"}, {"shawarma", "🌯"}, {"kebab", "🥙"}, {"kabob", "🥙"}, {"halal", "🥙"},

            // Asian, noodle, sushi, ramen, pho, Indian specialty
            {"panda express", "🥡"}, {"p.f. chang", "🥡"}, {"pf chang", "🥡"}, {"pei wei", "🥡"},
            {"benihana", "🍣"}, {"kura", "🍣"}, {"yoshinoya", "🍱"}, {"l&l hawaiian", "🍱"},
            {"bibibop", "🍚"}, {"marugame", "🍜"}, {"jinya", "🍜"}, {"noodles & company", "🍜"},
            {"noodles and company", "🍜"}, {"noodles & co", "🍜"}, {"gen korean", "🍖"},
            {"sushi", "🍣"}, {"poke", "🍣"}, {"izakaya", "🍣"}, {"ramen", "🍜"}, {"pho", "🍜"},
            {"noodle", "🍜"}, {"udon", "🍜"}, {"thai", "🍜"}, {"vietnamese", "🍜"}, {"korean", "🍜"},
            {"chinese", "🥡"}, {"wok", "🥡"}, {"dim sum", "🥟"}, {"dumpling", "🥟"},
            {"indian", "🍛"}, {"curry", "🍛"}, {"tandoori", "🍛"}, {"biryani", "🍛"},
            {"hibachi", "🍱"}, {"teppanyaki", "🍱"}, {"teriyaki", "🍱"}, {"bento", "🍱"},
            {"hot pot", "🍲"}, {"banh mi", "🥖"},

            // Italian & pasta specialty
            {"olive garden", "🍝"}, {"fazoli", "🍝"}, {"carrabba", "🍝"}, {"maggiano", "🍝"},
            {"buca di beppo", "🍝"}, {"trattoria", "🍝"}, {"osteria", "🍝"}, {"ristorante", "🍝"},
            {"italian", "🍝"}, {"pasta", "🍝"},

            // Breakfast & diner specialty
            {"ihop", "🥞"}, {"waffle house", "🧇"}, {"original pancake", "🥞"}, {"keke's", "🥞"},
            {"another broken egg", "🍳"}, {"eggs up", "🍳"}, {"first watch", "🍳"}, {"snooze", "🍳"},
            {"biscuitville", "🥐"}, {"maple street biscuit", "🥐"}, {"pancake", "🥞"}, {"waffle", "🧇"},

            // Steak, BBQ, seafood, hot dog & salad specialty
            {"outback", "🥩"}, {"texas roadhouse", "🥩"}, {"longhorn", "🥩"}, {"ruth's chris", "🥩"},
            {"fleming's", "🥩"}, {"morton's", "🥩"}, {"capital grille", "🥩"}, {"fogo de chao", "🥩"},
            {"texas de brazil", "🥩"}, {"chophouse", "🥩"}, {"churrascaria", "🥩"}, {"steakhouse", "🥩"},
            {"mission bbq", "🍖"}, {"dickey's", "🍖"}, {"famous dave", "🍖"}, {"city barbeque", "🍖"},
            {"city bbq", "🍖"}, {"sonny's bbq", "🍖"}, {"smokey bones", "🍖"}, {"rudy's", "🍖"},
            {"jim 'n nick", "🍖"}, {"smokehouse", "🍖"}, {"bbq", "🍖"}, {"barbeque", "🍖"}, {"barbecue", "🍖"},
            {"red lobster", "🦞"}, {"long john silver", "🐟"}, {"captain d", "🐟"}, {"bonefish", "🐟"},
            {"joe's crab", "🦀"}, {"oyster bar", "🦪"}, {"crab house", "🦀"}, {"raw bar", "🦪"},
            {"seafood", "🦞"}, {"fish market", "🐟"},
            {"sweetgreen", "🥗"}, {"saladworks", "🥗"}, {"chopt", "🥗"}, {"crisp & green", "🥗"},
            {"just salad", "🥗"}, {"tender greens", "🥗"}, {"flower child", "🥗"}, {"salad", "🥗"},
            {"portillo", "🌭"}, {"wienerschnitzel", "🌭"},

            // Casual dining, pubs, breweries & broad multi-menu venues
            {"denny", "🍽️"}, {"cracker barrel", "🍽️"}, {"bob evans", "🍽️"}, {"perkins", "🍽️"},
            {"black bear diner", "🍽️"}, {"huddle house", "🍽️"}, {"shoney", "🍽️"}, {"village inn", "🍽️"},
            {"chili's", "🍽️"}, {"applebee", "🍽️"}, {"tgi fridays", "🍽️"}, {"yard house", "🍽️"},
            {"cheddar's", "🍽️"}, {"bj's restaurant", "🍽️"}, {"lazy dog", "🍽️"}, {"twin peaks", "🍽️"},
            {"dave & buster", "🍽️"}, {"true food kitchen", "🍽️"}, {"urban plates", "🍽️"},
            {"golden corral", "🍽️"}, {"skyline chili", "🍽️"}, {"gold star chili", "🍽️"},
            {"friendly's", "🍽️"}, {"cajun", "🍽️"}, {"creole", "🍽️"}, {"soul food", "🍽️"},
            {"brewery", "🍺"}, {"brewing", "🍺"}, {"taproom", "🍺"},
            {"bistro", "🍽️"}, {"brasserie", "🍽️"}, {"diner", "🍽️"}, {"grill", "🍽️"},
            {"tavern", "🍽️"}, {"pub", "🍽️"}, {"kitchen", "🍽️"}, {"eatery", "🍽️"}, {"restaurant", "🍽️"},

            // Grocery & supermarkets
            {"target", "🛒"}, {"walmart", "🛒"}, {"kroger", "🛒"}, {"aldi", "🛒"}, {"lidl", "🛒"},
            {"meijer", "🛒"}, {"publix", "🛒"}, {"safeway", "🛒"}, {"albertsons", "🛒"},
            {"trader joe", "🛒"}, {"whole foods", "🛒"}, {"costco", "🛒"}, {"sam's club", "🛒"},
            {"bj's wholesale", "🛒"}, {"wegmans", "🛒"}, {"h-e-b", "🛒"}, {"heb", "🛒"},
            {"central market", "🛒"}, {"sprouts", "🛒"}, {"fresh market", "🛒"}, {"earth fare", "🛒"},
            {"food lion", "🛒"}, {"giant eagle", "🛒"}, {"giant", "🛒"}, {"hy-vee", "🛒"},
            {"winn-dixie", "🛒"}, {"h mart", "🛒"}, {"99 ranch", "🛒"}, {"mitsuwa", "🛒"},
            {"winco", "🛒"}, {"smart & final", "🛒"}, {"ralphs", "🛒"}, {"vons", "🛒"},
            {"pavilions", "🛒"}, {"jewel-osco", "🛒"}, {"acme", "🛒"}, {"shaw's", "🛒"},
            {"stop & shop", "🛒"}, {"shoprite", "🛒"}, {"market basket", "🛒"}, {"hannaford", "🛒"},
            {"price chopper", "🛒"}, {"stater bros", "🛒"}, {"fry's", "🛒"}, {"king soopers", "🛒"},
            {"smith's", "🛒"}, {"fred meyer", "🛒"}, {"qfc", "🛒"}, {"harris teeter", "🛒"},
            {"dillons", "🛒"}, {"raley's", "🛒"}, {"save mart", "🛒"}, {"ingles", "🛒"},
            {"piggly wiggly", "🛒"}, {"food city", "🛒"}, {"schnucks", "🛒"}, {"brookshire", "🛒"},
            {"dashmart", "🛒"}, {"gopuff", "🛒"}, {"supermarket", "🛒"}, {"grocery", "🛒"}, {"market", "🛒"},

            // Pharmacy, convenience, alcohol, pets, flowers & retail
            {"cvs", "🛍️"}, {"walgreens", "🛍️"}, {"rite aid", "🛍️"}, {"pharmacy", "💊"},
            {"7-eleven", "🛍️"}, {"7 eleven", "🛍️"}, {"wawa", "🛍️"}, {"sheetz", "🛍️"},
            {"speedway", "🛍️"}, {"circle k", "🛍️"}, {"quiktrip", "🛍️"}, {"kwik trip", "🛍️"},
            {"kwik star", "🛍️"}, {"casey's", "🛍️"}, {"racetrac", "🛍️"}, {"buc-ee", "🛍️"},
            {"maverik", "🛍️"}, {"cumberland farms", "🛍️"}, {"royal farms", "🛍️"}, {"getgo", "🛍️"},
            {"thorntons", "🛍️"}, {"ampm", "🛍️"}, {"am/pm", "🛍️"}, {"dollar general", "🛍️"},
            {"family dollar", "🛍️"}, {"dollar tree", "🛍️"}, {"five below", "🛍️"}, {"big lots", "🛍️"},
            {"total wine", "🍷"}, {"bevmo", "🍷"}, {"spec's", "🍾"}, {"binny's", "🍾"},
            {"abc fine wine", "🍷"}, {"wine & spirits", "🍷"}, {"bottle shop", "🍾"}, {"liquor", "🍾"},
            {"petsmart", "🐾"}, {"petco", "🐾"}, {"pet supplies", "🐾"}, {"chewy", "🐾"},
            {"florist", "💐"}, {"florals", "💐"}, {"flowers", "💐"}, {"edible arrangements", "🍓"},
            {"best buy", "🛍️"}, {"sephora", "🛍️"}, {"ulta", "🛍️"}, {"bath & body", "🛍️"},
            {"lowe's", "🛍️"}, {"home depot", "🛍️"}, {"menards", "🛍️"}, {"ace hardware", "🛍️"},
            {"autozone", "🛍️"}, {"staples", "🛍️"}, {"office depot", "🛍️"}, {"michaels", "🛍️"},
            {"party city", "🎈"}, {"gamestop", "🛍️"}, {"dick's sporting", "🛍️"}, {"barnes & noble", "🛍️"}
    };

    private static final String[] DRINK_HINTS = {
            "drink", "drinks", "soda", "coke", "pepsi", "sprite", "fanta", "lemonade", "limeade",
            "shake", "milkshake", "smoothie", "slush", "slushie", "slurpee", "icee", "freeze",
            "baja blast", "frappe", "frapp", "refresher", "tea", "boba", "coffee", "latte",
            "espresso", "cappuccino", "macchiato", "mocha", "frappuccino", "cold brew", "juice",
            "horchata", "beverage", "fountain", "gatorade", "powerade", "bodyarmor", "root beer",
            "dr pepper", "mountain dew", "mtn dew", "red bull", "monster", "celsius", "kombucha",
            "agua fresca", "arnold palmer", "lassi"
    };

    private static final String[] DRINK_EMOJIS = {"☕", "🧋", "🍵", "🥤", "🧃", "💧", "🍋", "🥛", "🍺", "🍷", "🥂", "🥃", "🥫"};

    /**
     * One or two complementary emojis for this order: matched strictly from read food items when present, else from
     * a recognized store chain/cuisine, else {@code 🛒} for Shop & Deliver or "" when unknown.
     */
    static String forOrder(List<String> foodItems, String storeName, boolean shopping) {
        return forOrderExcluding(foodItems, storeName, shopping, null, true);
    }

    /**
     * Picks one unused food/store emoji (or up to two complementary item emojis when {@code allowPair} is true) while
     * strictly avoiding every emoji in {@code used}. Returns "" if every factually justified emoji was already used.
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
                        || ("🍟".equals(primary) && "🍔".equals(candidate))
                        || ("🌮".equals(primary) && ("🥑".equals(candidate) || "🌯".equals(candidate)))
                        || ("🍕".equals(primary) && ("🍗".equals(candidate) || "🥖".equals(candidate)))) {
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
     * 1) If real food items matched, ALL distinct matched emojis across those items (never padded with a guessed store).
     * 2) Otherwise, the store's chain/cuisine/category icon if recognized.
     * 3) Otherwise, {@code 🛒} for Shop & Deliver, or empty list.
     */
    static List<String> collectOrderEmojis(List<String> foodItems, String storeName, boolean shopping) {
        List<String> out = new ArrayList<>();
        if (foodItems != null) {
            for (String item : foodItems) {
                for (String match : matchFoods(item)) {
                    if (!out.contains(match)) out.add(match);
                }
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

    /**
     * Extracts ALL distinct matching food/drink/grocery emojis from a single item string in left-to-right appearance
     * order (e.g. "Orange Chicken & Fried Rice" returns {@code ["🥡", "🍚"]}), masking matched multi-word phrases so
     * compound dishes never emit stray sub-words.
     */
    static List<String> matchFoods(String raw) {
        if (raw == null) return matchFoodsNow(null);
        String found = MATCHED.of(raw);
        return found.isEmpty() ? new ArrayList<>() : new ArrayList<>(java.util.Arrays.asList(found.split("\n")));
    }

    private static final LabelMemo MATCHED = new LabelMemo(raw -> String.join("\n", matchFoodsNow(raw)));

    private static List<String> matchFoodsNow(String raw) {
        List<String> out = new ArrayList<>();
        String text = normalize(raw);
        if (text.isEmpty()) return out;
        List<int[]> hitIndices = new ArrayList<>();
        List<String> hitEmojis = new ArrayList<>();
        StringBuilder remaining = new StringBuilder(text);
        for (String[] pair : FOOD_PHRASES) {
            int idx = maskPhraseFirstIndex(remaining, pair[0]);
            if (idx >= 0) {
                hitIndices.add(new int[]{idx, hitEmojis.size()});
                hitEmojis.add(pair[1]);
            }
        }
        String leftover = remaining.toString();
        for (String[] pair : FOOD_WORDS) {
            int idx = findWordFlexible(leftover, pair[0]);
            if (idx >= 0) {
                hitIndices.add(new int[]{idx, hitEmojis.size()});
                hitEmojis.add(pair[1]);
            }
        }
        hitIndices.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        for (int[] hit : hitIndices) {
            String emoji = hitEmojis.get(hit[1]);
            if (!out.contains(emoji)) out.add(emoji);
        }
        return out;
    }

    static String matchFood(String raw) {
        List<String> found = matchFoods(raw);
        return found.isEmpty() ? null : found.get(0);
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
            if (hint.indexOf(' ') >= 0 ? findPhrase(text, hint) >= 0 : findWordFlexible(text, hint) >= 0) return true;
        }
        return false;
    }

    /** Masks all whole-boundary occurrences of {@code phrase} in {@code buf} and returns the first match index or -1. */
    private static int maskPhraseFirstIndex(StringBuilder buf, String phrase) {
        int first = -1;
        String s = buf.toString();
        int at = s.indexOf(phrase);
        while (at >= 0) {
            boolean leftOk = at == 0 || !Character.isLetterOrDigit(s.charAt(at - 1));
            int end = at + phrase.length();
            boolean rightOk = end == s.length() || !Character.isLetterOrDigit(s.charAt(end));
            if (leftOk && rightOk) {
                if (first < 0) first = at;
                for (int i = at; i < end; i++) buf.setCharAt(i, ' ');
                s = buf.toString();
            }
            at = s.indexOf(phrase, at + 1);
        }
        return first;
    }

    private static int findPhrase(String text, String phrase) {
        int at = text.indexOf(phrase);
        while (at >= 0) {
            boolean leftOk = at == 0 || !Character.isLetterOrDigit(text.charAt(at - 1));
            int end = at + phrase.length();
            boolean rightOk = end == text.length() || !Character.isLetterOrDigit(text.charAt(end));
            if (leftOk && rightOk) return at;
            at = text.indexOf(phrase, at + 1);
        }
        return -1;
    }

    /**
     * Whole-word matcher with English food plural support ({@code -s}, {@code -es}, {@code -y -> -ies}) so singular
     * stems like "taco", "sandwich", "strawberry", and "pastry" match their plural forms automatically without
     * matching unrelated substrings (e.g. "sub" never matches "subtotal").
     */
    private static int findWordFlexible(String text, String stem) {
        int idx = findPhrase(text, stem);
        if (idx >= 0) return idx;
        if (stem.length() < 3) return -1;
        idx = findPhrase(text, stem + "s");
        if (idx >= 0) return idx;
        if (stem.endsWith("s") || stem.endsWith("x") || stem.endsWith("z")
                || stem.endsWith("ch") || stem.endsWith("sh") || stem.endsWith("o")) {
            idx = findPhrase(text, stem + "es");
            if (idx >= 0) return idx;
        }
        if (stem.endsWith("y") && stem.length() >= 4) {
            char beforeY = stem.charAt(stem.length() - 2);
            if ("aeiou".indexOf(beforeY) < 0) {
                return findPhrase(text, stem.substring(0, stem.length() - 1) + "ies");
            }
        }
        return -1;
    }

    private static String normalize(String raw) {
        if (raw == null) return "";
        String decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD);
        String ascii = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        return ascii.replace('’', '\'').toLowerCase(Locale.US).replaceAll("\\s+", " ").trim();
    }
}
