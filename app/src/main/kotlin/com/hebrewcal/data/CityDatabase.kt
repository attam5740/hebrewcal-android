package com.hebrewcal.data

data class CityData(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val nameHe: String = ""
) {
    val displayName: String get() = "$name, $country"
    val displayNameHe: String get() = nameHe.ifBlank { name }
}

object CityDatabase {

    val cities: List<CityData> = listOf(
        // United States
        CityData("New York City",    "USA",           40.7128,  -74.0060, "ניו יורק"),
        CityData("Los Angeles",      "USA",           34.0522, -118.2437, "לוס אנג'לס"),
        CityData("Miami",            "USA",           25.7617,  -80.1918, "מיאמי"),
        CityData("Chicago",          "USA",           41.8781,  -87.6298, "שיקגו"),
        CityData("Philadelphia",     "USA",           39.9526,  -75.1652, "פילדלפיה"),
        CityData("Boston",           "USA",           42.3601,  -71.0589, "בוסטון"),
        CityData("Washington DC",    "USA",           38.9072,  -77.0369, "וושינגטון"),
        CityData("San Francisco",    "USA",           37.7749, -122.4194, "סן פרנסיסקו"),
        CityData("Baltimore",        "USA",           39.2904,  -76.6122, "בולטימור"),
        CityData("Boca Raton",       "USA",           26.3683,  -80.1289, "בוקה רטון"),
        CityData("Fort Lauderdale",  "USA",           26.1224,  -80.1373, "פורט לודרדייל"),
        CityData("West Palm Beach",  "USA",           26.7153,  -80.0534, "ווסט פאלם ביץ'"),
        CityData("Houston",          "USA",           29.7604,  -95.3698, "יוסטון"),
        CityData("Dallas",           "USA",           32.7767,  -96.7970, "דאלאס"),
        CityData("Atlanta",          "USA",           33.7490,  -84.3880, "אטלנטה"),
        CityData("Phoenix",          "USA",           33.4484, -112.0740, "פיניקס"),
        CityData("Denver",           "USA",           39.7392, -104.9903, "דנוור"),
        CityData("Seattle",          "USA",           47.6062, -122.3321, "סיאטל"),
        CityData("San Diego",        "USA",           32.7157, -117.1611, "סן דייגו"),
        CityData("Portland",         "USA",           45.5051, -122.6750, "פורטלנד"),
        CityData("Las Vegas",        "USA",           36.1699, -115.1398, "לאס וגאס"),
        CityData("Detroit",          "USA",           42.3314,  -83.0458, "דטרויט"),
        CityData("Cleveland",        "USA",           41.4993,  -81.6944, "קליבלנד"),
        CityData("Minneapolis",      "USA",           44.9778,  -93.2650, "מיניאפוליס"),
        CityData("St. Louis",        "USA",           38.6270,  -90.1994, "סנט לואיס"),
        CityData("Pittsburgh",       "USA",           40.4406,  -79.9959, "פיטסבורג"),
        CityData("Cincinnati",       "USA",           39.1031,  -84.5120, "סינסינטי"),
        CityData("Columbus",         "USA",           39.9612,  -82.9988, "קולומבוס"),
        CityData("Hartford",         "USA",           41.7658,  -72.6851, "הארטפורד"),
        CityData("New Haven",        "USA",           41.3083,  -72.9279, "ניו הייבן"),
        CityData("Providence",       "USA",           41.8240,  -71.4128, "פרובידנס"),
        CityData("Rochester",        "USA",           43.1566,  -77.6088, "רוצ'סטר"),
        CityData("Buffalo",          "USA",           42.8864,  -78.8784, "באפלו"),
        CityData("Richmond",         "USA",           37.5407,  -77.4360, "ריצ'מונד"),
        CityData("Orlando",          "USA",           28.5383,  -81.3792, "אורלנדו"),
        CityData("Tampa",            "USA",           27.9506,  -82.4572, "טמפה"),
        CityData("Albany",           "USA",           42.6526,  -73.7562, "אולבני"),
        CityData("Nashville",        "USA",           36.1627,  -86.7816, "נאשוויל"),

        // Israel
        CityData("Jerusalem",        "Israel",        31.7683,   35.2137, "ירושלים"),
        CityData("Tel Aviv",         "Israel",        32.0853,   34.7818, "תל אביב"),
        CityData("Haifa",            "Israel",        32.7940,   35.0176, "חיפה"),
        CityData("Bnei Brak",        "Israel",        32.0833,   34.8333, "בני ברק"),
        CityData("Beersheba",        "Israel",        31.2518,   34.7915, "באר שבע"),
        CityData("Netanya",          "Israel",        32.3286,   34.8597, "נתניה"),
        CityData("Ashdod",           "Israel",        31.8044,   34.6553, "אשדוד"),
        CityData("Petah Tikva",      "Israel",        32.0870,   34.8878, "פתח תקווה"),
        CityData("Rishon LeZion",    "Israel",        31.9642,   34.8008, "ראשון לציון"),
        CityData("Rehovot",          "Israel",        31.8969,   34.8097, "רחובות"),
        CityData("Holon",            "Israel",        32.0111,   34.7792, "חולון"),
        CityData("Bat Yam",          "Israel",        32.0172,   34.7506, "בת ים"),
        CityData("Ramat Gan",        "Israel",        32.0833,   34.8167, "רמת גן"),
        CityData("Ashkelon",         "Israel",        31.6659,   34.5710, "אשקלון"),
        CityData("Herzliya",         "Israel",        32.1644,   34.8432, "הרצליה"),
        CityData("Kfar Saba",        "Israel",        32.1790,   34.9075, "כפר סבא"),
        CityData("Modiin",           "Israel",        31.8993,   35.0108, "מודיעין"),
        CityData("Nahariya",         "Israel",        33.0060,   35.0981, "נהריה"),
        CityData("Tiberias",         "Israel",        32.7940,   35.5300, "טבריה"),
        CityData("Tzfat",            "Israel",        32.9658,   35.4960, "צפת"),

        // Canada
        CityData("Toronto",          "Canada",        43.6532,  -79.3832, "טורונטו"),
        CityData("Montreal",         "Canada",        45.5017,  -73.5673, "מונטריאול"),
        CityData("Vancouver",        "Canada",        49.2827, -123.1207, "ונקובר"),
        CityData("Ottawa",           "Canada",        45.4215,  -75.6919, "אוטווה"),
        CityData("Winnipeg",         "Canada",        49.8951,  -97.1384, "וויניפג"),

        // United Kingdom
        CityData("London",           "UK",            51.5074,   -0.1278, "לונדון"),
        CityData("Manchester",       "UK",            53.4808,   -2.2426, "מנצ'סטר"),
        CityData("Leeds",            "UK",            53.8008,   -1.5491, "לידס"),
        CityData("Glasgow",          "UK",            55.8642,   -4.2518, "גלזגו"),

        // Western Europe
        CityData("Paris",            "France",        48.8566,    2.3522, "פריז"),
        CityData("Strasbourg",       "France",        48.5734,    7.7521, "שטרסבורג"),
        CityData("Lyon",             "France",        45.7640,    4.8357, "ליון"),
        CityData("Antwerp",          "Belgium",       51.2194,    4.4025, "אנטוורפן"),
        CityData("Brussels",         "Belgium",       50.8503,    4.3517, "בריסל"),
        CityData("Amsterdam",        "Netherlands",   52.3676,    4.9041, "אמסטרדם"),
        CityData("Berlin",           "Germany",       52.5200,   13.4050, "ברלין"),
        CityData("Frankfurt",        "Germany",       50.1109,    8.6821, "פרנקפורט"),
        CityData("Munich",           "Germany",       48.1351,   11.5820, "מינכן"),
        CityData("Vienna",           "Austria",       48.2082,   16.3738, "וינה"),
        CityData("Zurich",           "Switzerland",   47.3769,    8.5417, "ציריך"),
        CityData("Geneva",           "Switzerland",   46.2044,    6.1432, "ז'נבה"),
        CityData("Rome",             "Italy",         41.9028,   12.4964, "רומא"),
        CityData("Milan",            "Italy",         45.4642,    9.1900, "מילאנו"),
        CityData("Stockholm",        "Sweden",        59.3293,   18.0686, "שטוקהולם"),
        CityData("Copenhagen",       "Denmark",       55.6761,   12.5683, "קופנהגן"),

        // Eastern Europe
        CityData("Budapest",         "Hungary",       47.4979,   19.0402, "בודפשט"),
        CityData("Prague",           "Czech Republic",50.0755,   14.4378, "פראג"),
        CityData("Warsaw",           "Poland",        52.2297,   21.0122, "ורשה"),
        CityData("Krakow",           "Poland",        50.0647,   19.9450, "קרקוב"),
        CityData("Kiev",             "Ukraine",       50.4501,   30.5234, "קייב"),
        CityData("Odessa",           "Ukraine",       46.4825,   30.7233, "אודסה"),
        CityData("Moscow",           "Russia",        55.7558,   37.6173, "מוסקווה"),
        CityData("St. Petersburg",   "Russia",        59.9343,   30.3351, "סנקט פטרבורג"),

        // Latin America
        CityData("Buenos Aires",     "Argentina",    -34.6037,  -58.3816, "בואנוס איירס"),
        CityData("Sao Paulo",        "Brazil",       -23.5505,  -46.6333, "סאו פאולו"),
        CityData("Rio de Janeiro",   "Brazil",       -22.9068,  -43.1729, "ריו דה ז'נרו"),
        CityData("Mexico City",      "Mexico",        19.4326,  -99.1332, "מקסיקו סיטי"),
        CityData("Guadalajara",      "Mexico",        20.6597, -103.3496, "גוואדלחרה"),
        CityData("Montevideo",       "Uruguay",      -34.9011,  -56.1645, "מונטווידאו"),
        CityData("Santiago",         "Chile",        -33.4489,  -70.6693, "סנטיאגו"),
        CityData("Lima",             "Peru",         -12.0464,  -77.0428, "לימה"),
        CityData("Bogota",           "Colombia",       4.7110,  -74.0721, "בוגוטה"),
        CityData("Panama City",      "Panama",         8.9936,  -79.5197, "פנמה סיטי"),
        CityData("Caracas",          "Venezuela",     10.4806,  -66.9036, "קראקס"),

        // Australia & Pacific
        CityData("Melbourne",        "Australia",    -37.8136,  144.9631, "מלבורן"),
        CityData("Sydney",           "Australia",    -33.8688,  151.2093, "סידני"),

        // Africa & Middle East
        CityData("Johannesburg",     "South Africa", -26.2041,   28.0473, "יוהנסבורג"),
        CityData("Cape Town",        "South Africa", -33.9249,   18.4241, "קייפטאון"),
        CityData("Casablanca",       "Morocco",       33.5731,   -7.5898, "קזבלנקה"),
        CityData("Baku",             "Azerbaijan",    40.4093,   49.8671, "באקו")
    )

    fun search(query: String): List<CityData> {
        if (query.isBlank()) return emptyList()
        val q = query.trim().lowercase()
        return cities.filter { city ->
            city.name.lowercase().contains(q) || city.country.lowercase().contains(q)
        }.take(8)
    }

    fun findByDisplayName(displayName: String): CityData? =
        cities.firstOrNull { it.displayName == displayName }

    fun findNearest(latitude: Double, longitude: Double): CityData =
        cities.minByOrNull { city ->
            val dLat = city.latitude - latitude
            val dLng = city.longitude - longitude
            dLat * dLat + dLng * dLng
        } ?: cities.first()

    fun hebrewNameFor(typed: String): String {
        val t = typed.trim()
        val c = cities.firstOrNull {
            it.name.equals(t, ignoreCase = true) || it.displayName.equals(t, ignoreCase = true)
        }
        return c?.nameHe?.takeIf { it.isNotBlank() } ?: typed
    }
}
