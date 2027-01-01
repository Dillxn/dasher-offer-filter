package com.local.dasherfilter;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.SystemClock;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * In-memory GPS location awareness relative to the active delivery's pickup store and drop-off destination.
 *
 * <p>Used strictly when optional Customer delivery messages is enabled so Offer Filter knows whether the driver is
 * still at the pickup store, en route, or near the customer's drop-off (preventing false drop-off prompts before
 * leaving the store) and can show that relative GPS status on the prompt card. Never writes any address or
 * coordinate to storage, logs, history, or reports; everything is cleared on delivery end, customer switch, toggle
 * off, Clear history, or service stop.
 */
final class DeliveryLocation {
    /** Freshness window for a precise GPS/fused fix (Dasher runs active GPS during deliveries). */
    static final long PRECISE_FRESH_MS = 90_000L;
    /** Freshness window for a coarse/network fallback fix. */
    static final long COARSE_FRESH_MS = 180_000L;
    /** Maximum accuracy (meters) treated as precise GPS. */
    static final float PRECISE_ACCURACY_METERS = 120f;
    /** Maximum accuracy (meters) usable even for coarse multi-mile checks. */
    static final float MAX_USABLE_ACCURACY_METERS = 1_500f;
    /** Automate dash steps' arrival (0.6.87): the oldest fix it acts on, and the fastest speed counted as arriving. */
    /**
     * Automate dash steps' arrival (0.6.88, tightened after the owner's dash on 0.6.87: "ended gps before I arrived at
     * restaurant"; 0.6.87 took any fix within 150 m below 4.5 m/s, so slow traffic near the store was an arrival): a
     * precise fix at most this old, this accurate, this close to the store's pin and this slow (parked, not creeping).
     */
    static final long ARRIVAL_FIX_MS = 15_000L;
    static final float ARRIVAL_SPEED_MPS = 1.2f;
    static final float ARRIVAL_ACCURACY_METERS = 50f;
    static final double ARRIVAL_RADIUS_METERS = 110.0;
    /** A drive-through (0.8.8): see {@link Proximity#rollingAtPickup}. */
    static final long ROLLING_FIX_MS = 5_000L;
    static final float ROLLING_ACCURACY_METERS = 20f;
    static final double ROLLING_RADIUS_METERS = 50.0;
    static final float ROLLING_SPEED_MPS = 2.5f;
    static final float ROLLING_OVER_SPEED_MPS = 6f;
    static final double DROP_OFF_RADIUS_METERS = 80.0;
    static final double CUSTOMER_DOOR_METERS = 45.0;
    static final float CUSTOMER_DOOR_ACCURACY_METERS = 20f;
    /** Rolling up to the door (0.8.1; it was 2.2): the owner left directions first at 20 m, 2.3 m/s and 30 m, 3.1 m/s. */
    static final float CUSTOMER_DOOR_SPEED_MPS = 3.5f;
    /** Parking within {@link #DROP_OFF_RADIUS_METERS} (0.8.1; it was the store's 1.2): first at 80 m, 1.3 and 1.4 m/s. */
    static final float CUSTOMER_PARKED_SPEED_MPS = 1.5f;
    /** How far past the store's pin "On my way" may still go (0.6.97). */
    static final double ON_THE_WAY_MAX_METERS = 400.0;
    /** Reject geocoded results farther than this from the driver's current GPS fix (guards wrong-state matches). */
    static final double MAX_GEOCODE_DISTANCE_METERS = 80_000.0;
    /** Half-width in degrees (~50 km) of the local bounding box biasing Geocoder lookups near the driver. */
    private static final double GEOCODE_BOX_DEG = 0.45;
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final double METERS_PER_MILE = 1_609.344;
    private static final double FEET_PER_METER = 3.28084;

    // Street address extraction mirroring PersonalText's proven US street / city-state-ZIP patterns.
    private static final String STATES = "AL|AK|AZ|AR|CA|CO|CT|DE|DC|FL|GA|HI|ID|IL|IN|IA|KS|KY|LA|ME|MD|MA|MI|MN|MS|"
            + "MO|MT|NE|NV|NH|NJ|NM|NY|NC|ND|OH|OK|OR|PA|PR|RI|SC|SD|TN|TX|UT|VT|VA|WA|WV|WI|WY";
    private static final String DIRECTION = "(?:[NSEW]|NE|NW|SE|SW|North|South|East|West)\\.?";
    private static final String STREET_TYPE = "(?i:St|Street|Ave|Av|Avenue|Rd|Road|Blvd|Boulevard|Dr|Drive"
            + "|Ln|Lane|Way|Ct|Court|Pl|Place|Pkwy|Pky|Parkway|Cir|Circle|Hwy|Highway|Ter|Terrace|Trl|Trail|Sq|Square"
            + "|Pike|Plz|Plaza|Aly|Alley|Xing|Crossing|Cv|Cove|Loop|Expy|Expressway|Fwy|Freeway|Tpke|Turnpike)";
    private static final String STREET_WORDS = "(?:" + DIRECTION + " )?"
            + "(?:(?:[\\p{L}][\\p{L}'’.-]*|\\d{1,3}(?:st|nd|rd|th)) ){1,4}" + STREET_TYPE + "\\b\\.?"
            + "(?: (?:[NSEW]|NE|NW|SE|SW)\\b\\.?)?";
    /**
     * An address on a numbered road (0.7.22): "1162 U.S. 31 W Bypass", "3065 KY-185", "500 Highway 68 80". Two digits of
     * house number at least, and a road number of one to four, so no figure of an offer reads as one.
     */
    static final String NUMBERED_ROAD = "(?<![\\w$:.,/#-])\\d{2,6}[A-Za-z]? (?:" + DIRECTION + " )?"
            + "(?:U\\.? ?S\\.?|(?i:Hwy|Highway|Route|Rte|Rt|State Route|State Road|County Road|SR|CR)\\.?"
            + "|(?:" + STATES + "))"
            + "(?: (?i:Hwy|Highway|Route|Rte|Rt)\\.?)?[ -]\\d{1,4}(?!\\d| ?(?i:mi|min|mins|hr|items?)\\b)(?:[ -]?[NSEW]\\b\\.?| (?:North|South|East|West)\\b)?"
            + "(?:[ /-]\\d{1,3}(?!\\d))?(?: (?i:Bypass|Byp|By-Pass|Business|Bus|" + STREET_TYPE.substring(4) + ")?\\b\\.?";
    private static final Pattern HOUSE_AND_STREET = Pattern.compile(
            "(?:(?<![\\w$:.,/#-])\\d{1,6}[A-Za-z]?(?:-\\d{1,5})? " + STREET_WORDS + ")|(?:" + NUMBERED_ROAD + ")");
    private static final String TOWN = "(?:[\\p{Lu}][\\p{L}'’.-]*(?: [\\p{Lu}][\\p{L}'’.-]*){0,3}, ?)?";
    private static final Pattern CITY_STATE_ZIP = Pattern.compile(
            "(?iu)(?<![\\p{L}\\d'’.-])" + TOWN + "\\b(?:" + STATES + ") "
                    + "\\d{5}(?:-\\d{4})?\\b(?:,? (?:USA|US|United States)\\b)?");
    private static final Pattern CITY_ZIP_STATE = Pattern.compile(
            "(?iu)(?<![\\p{L}\\d'’.$#/-])" + TOWN + "\\d{5}(?:-\\d{4})? (?:" + STATES + ")\\b"
                    + "(?:,? (?:USA|US|United States)\\b)?");

    /** One fresh position read from the phone's existing location providers. */
    static final class Fix {
        final double lat;
        final double lon;
        final float accuracyMeters;
        final boolean precise;
        /** How old the fix was when read, and the speed it reported (NaN when it reported none). */
        final long ageMs;
        final float speedMps;

        Fix(double lat, double lon, float accuracyMeters, boolean precise) {
            this(lat, lon, accuracyMeters, precise, 0L, Float.NaN);
        }

        Fix(double lat, double lon, float accuracyMeters, boolean precise, long ageMs, float speedMps) {
            this.lat = lat;
            this.lon = lon;
            this.accuracyMeters = Math.max(0f, accuracyMeters);
            this.precise = precise;
            this.ageMs = Math.max(0L, ageMs);
            this.speedMps = speedMps;
        }
    }

    /** Immutable GPS proximity snapshot relative to the current delivery's pickup and drop-off anchors. */
    static final class Proximity {
        static final Proximity UNAVAILABLE = new Proximity(false, false, false, false, false, 0f,
                Double.NaN, Double.NaN, false, false, false);

        final boolean hasPermission;
        final boolean precisePermission;
        final boolean backgroundPermission;
        final boolean hasFix;
        final boolean preciseFix;
        final float fixAccuracyMeters;
        final double metersFromPickup;
        final double metersToDestination;
        final boolean pickupKnown;
        final boolean destinationKnown;
        final boolean destinationGeocoding;
        /** The fix's age when read and the speed it reported (NaN: none, or no fix), for the arrival step. */
        long fixAgeMs;
        float speedMps = Float.NaN;

        Proximity(boolean hasPermission, boolean precisePermission, boolean hasFix, boolean preciseFix,
                  float fixAccuracyMeters, double metersFromPickup, double metersToDestination,
                  boolean pickupKnown, boolean destinationKnown, boolean destinationGeocoding) {
            this(hasPermission, precisePermission, true, hasFix, preciseFix, fixAccuracyMeters,
                    metersFromPickup, metersToDestination, pickupKnown, destinationKnown, destinationGeocoding);
        }

        Proximity(boolean hasPermission, boolean precisePermission, boolean backgroundPermission,
                  boolean hasFix, boolean preciseFix, float fixAccuracyMeters, double metersFromPickup,
                  double metersToDestination, boolean pickupKnown, boolean destinationKnown,
                  boolean destinationGeocoding) {
            this.hasPermission = hasPermission;
            this.precisePermission = precisePermission;
            this.backgroundPermission = backgroundPermission;
            this.hasFix = hasFix;
            this.preciseFix = preciseFix;
            this.fixAccuracyMeters = Math.max(0f, fixAccuracyMeters);
            this.metersFromPickup = metersFromPickup;
            this.metersToDestination = metersToDestination;
            this.pickupKnown = pickupKnown;
            this.destinationKnown = destinationKnown;
            this.destinationGeocoding = destinationGeocoding;
        }

        /** True when GPS positively places the driver at the pickup store (and not at an adjacent destination). */
        boolean isAtPickup() {
            if (!hasFix || !pickupKnown || !Double.isFinite(metersFromPickup)) return false;
            double atPickupRadius = Math.max(150.0, fixAccuracyMeters + 60.0);
            if (metersFromPickup > atPickupRadius) return false;
            // Edge case: customer lives right next door to the restaurant -> don't treat as stuck at pickup.
            if (destinationKnown && Double.isFinite(metersToDestination)
                    && metersToDestination <= Math.max(200.0, fixAccuracyMeters + 80.0)) {
                return false;
            }
            return true;
        }

        /**
         * Automate dash steps' arrival (0.6.88): {@link #isAtPickup()}, and closer: a precise fix at most
         * {@link #ARRIVAL_FIX_MS} old and {@link #ARRIVAL_ACCURACY_METERS} accurate, within
         * {@link #ARRIVAL_RADIUS_METERS} of the store's pin, that, when it reports a speed, is no faster than
         * {@link #ARRIVAL_SPEED_MPS} (a car passing or creeping past the store is not arriving at it). The service also
         * asks for it to hold, in one place, for its dwell.
         */
        boolean arrivedAtPickup() {
            if (!isAtPickup() || !preciseFix || fixAgeMs > ARRIVAL_FIX_MS) return false;
            if (fixAccuracyMeters > ARRIVAL_ACCURACY_METERS || metersFromPickup > ARRIVAL_RADIUS_METERS) return false;
            return Float.isNaN(speedMps) || speedMps <= ARRIVAL_SPEED_MPS;
        }

        /**
         * At the store without ever standing still (0.8.8; the owner of 31 December 2026: "i was in drive through bc i
         * never was stopped"): right at its pin by a fresh, accurate fix. A crawl counts; once Dasher has closed its own
         * directions there ({@code directionsOver}), so does driving slowly round the building. The service asks for it
         * to hold a few seconds. Never as far out as {@link #arrivedAtPickup}: traffic passes there (0.6.87).
         */
        boolean rollingAtPickup(boolean directionsOver) {
            return isAtPickup() && preciseFix && fixAgeMs <= ROLLING_FIX_MS && fixAccuracyMeters <= ROLLING_ACCURACY_METERS
                    && metersFromPickup <= ROLLING_RADIUS_METERS && !Float.isNaN(speedMps)
                    && speedMps <= (directionsOver ? ROLLING_OVER_SPEED_MPS : ROLLING_SPEED_MPS);
        }

        /** True when GPS positively confirms the driver has physically moved away from the pickup store. */
        boolean hasLeftPickup() {
            return hasFix && pickupKnown && Double.isFinite(metersFromPickup)
                    && (metersFromPickup - fixAccuracyMeters >= 180.0);
        }

        /**
         * Whether GPS places you well along the drive from the store (0.6.97; the owner: "it just sent on my way to a
         * customer when I was at their house"): more than {@link #ON_THE_WAY_MAX_METERS} past the store's pin, the
         * fix's accuracy aside. "On my way" is then too late.
         */
        boolean drivenFromPickup() {
            return hasFix && pickupKnown && Double.isFinite(metersFromPickup)
                    && metersFromPickup - fixAccuracyMeters > ON_THE_WAY_MAX_METERS;
        }

        /** True when GPS positively places the driver near the customer's drop-off destination. */
        boolean isNearDestination() {
            return hasFix && destinationKnown && Double.isFinite(metersToDestination)
                    && metersToDestination <= Math.max(180.0, fixAccuracyMeters + 100.0);
        }

        /** Parked at the customer's address by a fresh precise fix (0.7.39), as {@link #arrivedAtPickup} is for the store. */
        boolean parkedAtDestination() {
            if (!hasFix || !destinationKnown || !preciseFix || fixAgeMs > ARRIVAL_FIX_MS) return false;
            if (!(metersToDestination <= DROP_OFF_RADIUS_METERS) || fixAccuracyMeters > ARRIVAL_ACCURACY_METERS) return false;
            return Float.isNaN(speedMps) || speedMps <= CUSTOMER_PARKED_SPEED_MPS;
        }

        /**
         * Right at the customer's address and all but stopped (0.7.67; the owner, 26 December 2026: "it didn't arrive at
         * customer address well either automatically to leave the gps"): nearer than parked asks, a crawl allowed.
         */
        boolean atCustomerDoor() {
            return hasFix && destinationKnown && preciseFix && fixAgeMs <= ARRIVAL_FIX_MS
                    && metersToDestination <= CUSTOMER_DOOR_METERS && fixAccuracyMeters <= CUSTOMER_DOOR_ACCURACY_METERS
                    && !Float.isNaN(speedMps) && speedMps <= CUSTOMER_DOOR_SPEED_MPS;
        }

        /** True when GPS positively confirms the driver is still far from the customer's drop-off destination. */
        boolean isFarFromDestination() {
            return hasFix && destinationKnown && Double.isFinite(metersToDestination)
                    && (metersToDestination - fixAccuracyMeters > 350.0);
        }

        /**
         * True when GPS proves the driver cannot have dropped off the order yet (still physically at the pickup store
         * or still more than ~0.22 mi away from the customer's geocoded drop-off destination).
         */
        boolean blocksDropOff() {
            return isAtPickup() || isFarFromDestination();
        }

        /** Concise, factual status label shown on MessagePromptCard so the driver sees relative GPS awareness. */
        String statusBadge(CustomerMessages.Stage stage) {
            if (!hasPermission) return "GPS off";
            if (!precisePermission) {
                if (isFarFromDestination()) return formatDistance(metersToDestination) + " to drop-off";
                return "Approx GPS";
            }
            if (!hasFix) return backgroundPermission ? "Waiting for GPS" : "Allow GPS all the time";
            if (stage == CustomerMessages.Stage.GREETING || stage == CustomerMessages.Stage.WAITING_UPDATE
                    || stage == CustomerMessages.Stage.ARRIVED) {
                if (isAtPickup()) return "At pickup (GPS)";
                if (pickupKnown && Double.isFinite(metersFromPickup)) {
                    return formatDistance(metersFromPickup) + " to pickup";
                }
                return "GPS active";
            }
            if (stage == CustomerMessages.Stage.DROP_OFF) {
                if (isNearDestination()) return "At destination (GPS)";
                if (destinationKnown && Double.isFinite(metersToDestination)) {
                    return formatDistance(metersToDestination) + " to drop-off";
                }
                if (hasLeftPickup()) return formatDistance(metersFromPickup) + " from store";
                return "GPS active";
            }
            // ON_THE_WAY
            if (isNearDestination()) return "Near drop-off (GPS)";
            if (destinationKnown && Double.isFinite(metersToDestination)) {
                return formatDistance(metersToDestination) + " to drop-off";
            }
            if (isAtPickup()) return "At store (GPS)";
            if (hasLeftPickup()) return formatDistance(metersFromPickup) + " from store";
            if (destinationGeocoding) return "Locating drop-off…";
            return "GPS active";
        }
    }

    /** Forward geocoder abstraction (replaced only by local probes/tests). */
    interface ForwardLookup {
        List<Address> find(Context context, String query, Fix bias) throws IOException;
    }

    @SuppressWarnings("deprecation")
    static final ForwardLookup GEOCODER = (context, query, bias) -> {
        Geocoder geocoder = new Geocoder(context, Locale.getDefault());
        if (bias != null) {
            double minLat = Math.max(-85.0, bias.lat - GEOCODE_BOX_DEG);
            double maxLat = Math.min(85.0, bias.lat + GEOCODE_BOX_DEG);
            double minLon = Math.max(-180.0, bias.lon - GEOCODE_BOX_DEG);
            double maxLon = Math.min(180.0, bias.lon + GEOCODE_BOX_DEG);
            List<Address> local = geocoder.getFromLocationName(query, 1, minLat, minLon, maxLat, maxLon);
            if (local != null && !local.isEmpty()) return local;
        }
        return geocoder.getFromLocationName(query, 1);
    };
    static volatile ForwardLookup forwardLookup = GEOCODER;

    private static final ExecutorService GEOCODE_EXEC = Executors.newSingleThreadExecutor();

    private DeliveryLocation() {}

    static boolean hasPrecisePermission(Context context) {
        return context != null && context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    static boolean hasAnyPermission(Context context) {
        return context != null && (hasPrecisePermission(context)
                || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED);
    }

    /** True when precise GPS is allowed all the time so it stays active while Dasher is in front. */
    static boolean hasReadyLocation(Context context) {
        return hasPrecisePermission(context) && AreaMap.hasBackgroundPermission(context);
    }

    /** Human-readable status for Settings → Message style & stages. */
    static String permissionSummary(Context context) {
        if (hasReadyLocation(context)) {
            return "Precise GPS active (all the time) — compares your GPS to pickup & drop-off";
        }
        if (hasPrecisePermission(context)) {
            return "Precise GPS allowed while using app — allow All the time so it works while Dasher is open";
        }
        if (hasAnyPermission(context)) {
            return "Approximate location only — allow precise GPS for pickup vs drop-off accuracy";
        }
        return "Off — allow precise GPS to check distance to store and drop-off";
    }

    /** Reads the freshest, most accurate location fix the phone already holds (no active GPS polling). */
    static Fix currentFix(Context context) {
        if (!hasAnyPermission(context)) return null;
        boolean precisePerm = hasPrecisePermission(context);
        LocationManager manager = context.getSystemService(LocationManager.class);
        if (manager == null) return null;
        List<String> providers;
        try {
            providers = manager.getAllProviders();
        } catch (RuntimeException unavailable) {
            return null;
        }
        Location best = null;
        long bestAge = Long.MAX_VALUE;
        for (String provider : providers) {
            Location fix;
            try {
                fix = manager.getLastKnownLocation(provider);
            } catch (SecurityException | IllegalArgumentException refused) {
                continue;
            }
            if (fix == null) continue;
            long fixAge = ageMs(fix);
            float acc = fix.hasAccuracy() ? fix.getAccuracy() : 500f;
            boolean fixPrecise = precisePerm && fix.hasAccuracy() && acc <= PRECISE_ACCURACY_METERS;
            long maxAge = fixPrecise ? PRECISE_FRESH_MS : COARSE_FRESH_MS;
            if (fixAge > maxAge || fixAge < -60_000L || acc > MAX_USABLE_ACCURACY_METERS) continue;
            double lat = fix.getLatitude();
            double lon = fix.getLongitude();
            if (!validCoords(lat, lon)) continue;
            if (best == null) {
                best = fix;
                bestAge = fixAge;
            } else {
                float bestAcc = best.hasAccuracy() ? best.getAccuracy() : 500f;
                // Within 30 s of the freshest fix, prefer significantly better accuracy (GPS over network).
                if (fixAge + 30_000L < bestAge) {
                    best = fix;
                    bestAge = fixAge;
                } else if (Math.abs(fixAge - bestAge) <= 30_000L && acc < bestAcc) {
                    best = fix;
                    bestAge = fixAge;
                }
            }
        }
        if (best == null) return null;
        float acc = best.hasAccuracy() ? best.getAccuracy() : 500f;
        boolean fixPrecise = precisePerm && best.hasAccuracy() && acc <= PRECISE_ACCURACY_METERS;
        return new Fix(best.getLatitude(), best.getLongitude(), acc, fixPrecise, bestAge,
                best.hasSpeed() ? best.getSpeed() : Float.NaN);
    }

    /** Great-circle distance in meters between two WGS-84 coordinates. */
    static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLon / 2.0) * Math.sin(dLon / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0.0, 1.0 - a)));
        return EARTH_RADIUS_METERS * c;
    }

    static String formatDistance(double meters) {
        if (!Double.isFinite(meters) || meters < 0) return "";
        if (meters < 120.0) return "< 400 ft";
        if (meters < 400.0) {
            int feet = (int) (Math.round((meters * FEET_PER_METER) / 50.0) * 50L);
            return feet + " ft";
        }
        double miles = meters / METERS_PER_MILE;
        if (miles >= 10.0) return Math.round(miles) + " mi";
        return String.format(Locale.US, "%.1f mi", miles);
    }

    /**
     * Extracts a full US street address (with optional city/state/ZIP on the same or following Dasher label) strictly
     * in memory for local distance calculation. Never matches bare street names without a house number.
     */
    static String extractStreetAddress(List<String> labels) {
        if (labels == null || labels.isEmpty()) return "";
        for (int i = 0; i < labels.size(); i++) {
            String raw = OfferEvidence.normalize(labels.get(i));
            if (raw.isEmpty() || raw.length() > 140) continue;
            Matcher street = HOUSE_AND_STREET.matcher(raw);
            if (!street.find()) continue;
            String addr = street.group().trim();
            // Check if city/state/ZIP already follows on the same label.
            String tail = raw.substring(street.end()).trim();
            String sameCity = findCityStateZip(tail);
            if (!sameCity.isEmpty()) {
                return addr + ", " + sameCity;
            }
            // Otherwise check the next 1-2 labels (Dasher often puts street on one line and city/state/ZIP below).
            for (int j = i + 1; j <= i + 2 && j < labels.size(); j++) {
                String next = OfferEvidence.normalize(labels.get(j));
                if (next.isEmpty() || next.length() > 80) continue;
                String nextCity = findCityStateZip(next);
                if (!nextCity.isEmpty()) {
                    return addr + ", " + nextCity;
                }
            }
            return addr;
        }
        return "";
    }

    private static final Pattern HOUSE_FIRST = Pattern.compile("^\\d{1,6}[A-Za-z]?(?:-\\d{1,5})? +[\\p{L}\\d].*");
    /** A ZIP code beside a state, or one of nine digits: an order's number is neither. */
    private static final Pattern HAS_ZIP = Pattern.compile("\\b(?:" + STATES + "),? \\d{5}(?:-\\d{4})?(?!\\d)"
            + "|(?<!\\d)\\d{5}(?:-\\d{4})?,? (?:" + STATES + ")\\b|(?<![\\d-])\\d{5}-\\d{4}(?![\\d-])");

    /**
     * The store's address on Dasher's pickup screen (0.8.2): as {@link #extractStreetAddress} reads it, else by its
     * place. Under "Pickup from" come the store, a line that begins with a house number and one with a ZIP code; a
     * street written in a way the patterns do not know left the whole drive without the store's pin.
     */
    static String pickupStreetAddress(List<String> labels) {
        String known = extractStreetAddress(labels);
        if (!known.isEmpty() || labels == null) return known;
        int from = pickupHeading(labels);
        if (from < 0) return "";
        for (int i = from + 1; i <= from + 4 && i < labels.size(); i++) {
            String line = OfferEvidence.normalize(labels.get(i));
            if (line.length() > 100 || !HOUSE_FIRST.matcher(line).matches()) continue;
            if (HAS_ZIP.matcher(line.substring(line.indexOf(' '))).find()) return line;
            if (i + 1 >= labels.size()) return "";
            String town = OfferEvidence.normalize(labels.get(i + 1));
            if (town.length() <= 80 && HAS_ZIP.matcher(town).find()) return line + ", " + town;
        }
        return "";
    }

    private static int pickupHeading(List<String> labels) {
        for (int i = 0; i < labels.size(); i++) {
            String label = labels.get(i);
            if (label != null && label.trim().toLowerCase(Locale.US).matches("pick ?up from:?")) return i;
        }
        return -1;
    }

    /** How the lines under "Pickup from" are written when no address was read there (0.8.2): shapes, never a word. */
    static String unreadShape(List<String> labels) {
        int from = labels == null ? -1 : pickupHeading(labels);
        if (from < 0) return "no Pickup from heading";
        return NameTrail.shape(labels.subList(from + 1, Math.min(labels.size(), from + 5)));
    }

    private static String findCityStateZip(String text) {
        if (text == null || text.isEmpty()) return "";
        Matcher m = CITY_STATE_ZIP.matcher(text);
        if (m.find()) return m.group().trim();
        m = CITY_ZIP_STATE.matcher(text);
        if (m.find()) return m.group().trim();
        return "";
    }

    private static boolean validCoords(double lat, double lon) {
        return Double.isFinite(lat) && Double.isFinite(lon)
                && Math.abs(lat) <= 85.0 && Math.abs(lon) <= 180.0
                && !(lat == 0.0 && lon == 0.0);
    }

    private static long ageMs(Location fix) {
        if (fix.getElapsedRealtimeNanos() > 0) {
            return (SystemClock.elapsedRealtimeNanos() - fix.getElapsedRealtimeNanos()) / 1_000_000L;
        }
        return System.currentTimeMillis() - fix.getTime();
    }

    /**
     * Stateful in-memory tracker holding pickup and drop-off coordinates for the active delivery only.
     * Never writes to SharedPreferences, files, or logs; {@link #clear()} invalidates any pending geocoder call.
     */
    static final class Tracker {
        private final Object lock = new Object();
        private long generation;
        private double pickupLat = Double.NaN;
        private double pickupLon = Double.NaN;
        private boolean pickupFromGps;
        private String pickupAddress = "";
        /** How the last pickup screen wrote the address that was not read (0.8.2), "" when it was. */
        private String pickupShape = "";
        private double destLat = Double.NaN;
        private double destLon = Double.NaN;
        private String destAddress = "";
        private String pendingPickupGeocode = "";
        /** The accepted offer's own store address (0.7.30, memory only), for a pickup screen that shows none. */
        private String offerAddress = "";
        private String pendingDestGeocode = "";
        private int pickupChanges;

        /**
         * Updates pickup/destination anchors from the current Dasher screen and live GPS fix, returning the latest
         * relative proximity snapshot. Never reads location or geocodes unless Customer delivery messages is enabled.
         */
        Proximity observe(Context context, List<String> labels, boolean pickupScreen, boolean atStoreScreen,
                          boolean dropoffContext, Runnable onResolved) {
            boolean anyPerm = hasAnyPermission(context);
            boolean precisePerm = hasPrecisePermission(context);
            boolean bgPerm = context != null && AreaMap.hasBackgroundPermission(context);
            Fix fix = anyPerm ? currentFix(context) : null;
            String screenAddress = pickupScreen ? pickupStreetAddress(labels) : extractStreetAddress(labels);

            synchronized (lock) {
                // 1. If a genuinely different pickup street address appears (e.g. double-dash second store), reset.
                if (pickupScreen && !screenAddress.isEmpty() && !sameAddress(pickupAddress, screenAddress)) {
                    if (!pickupAddress.isEmpty()) {
                        pickupChanges++;
                        pickupLat = Double.NaN;
                        pickupLon = Double.NaN;
                        pickupFromGps = false;
                        pendingPickupGeocode = "";
                    }
                    pickupAddress = screenAddress;
                }
                if (pickupScreen && !atStoreScreen && labels != null) {
                    pickupShape = screenAddress.isEmpty() ? unreadShape(labels) : "";
                }
                // Anchor pickup store from GPS once when first confirmed at the store (so driving away while Dasher
                // still briefly displays a pickup screen does not drag the store anchor along with the car).
                if (atStoreScreen && fix != null && fix.precise && !pickupFromGps) {
                    pickupLat = fix.lat;
                    pickupLon = fix.lon;
                    pickupFromGps = true;
                }
                if (pickupScreen && pickupAddress.isEmpty() && !offerAddress.isEmpty()) pickupAddress = offerAddress;
                if (pickupScreen && !pickupAddress.isEmpty() && !pickupFromGps
                        && !validCoords(pickupLat, pickupLon)
                        && !pickupAddress.equalsIgnoreCase(pendingPickupGeocode)) {
                    pendingPickupGeocode = pickupAddress;
                    requestGeocode(context, pickupAddress, true, fix, generation, onResolved);
                }
                // 2. Anchor customer drop-off ONLY from non-pickup drop-off screens (never the store's address!).
                if (!pickupScreen && dropoffContext && !screenAddress.isEmpty()
                        && !sameAddress(pickupAddress, screenAddress)) {
                    if (!sameAddress(destAddress, screenAddress)) {
                        destAddress = screenAddress;
                        destLat = Double.NaN;
                        destLon = Double.NaN;
                        pendingDestGeocode = screenAddress;
                        requestGeocode(context, screenAddress, false, fix, generation, onResolved);
                    }
                }
                return snapshotLocked(anyPerm, precisePerm, bgPerm, fix);
            }
        }

        /** Computes current proximity without modifying anchors (e.g., on cadence timer or Swap). */
        Proximity current(Context context) {
            boolean anyPerm = hasAnyPermission(context);
            boolean precisePerm = hasPrecisePermission(context);
            boolean bgPerm = context != null && AreaMap.hasBackgroundPermission(context);
            Fix fix = anyPerm ? currentFix(context) : null;
            synchronized (lock) {
                return snapshotLocked(anyPerm, precisePerm, bgPerm, fix);
            }
        }

        /** The shape of a store's address that was not read, for the log (0.8.2): never a word of it. */
        String pickupShape() {
            synchronized (lock) {
                return pickupAddress.isEmpty() ? pickupShape : "";
            }
        }

        /** How many times Dasher's pickup screen has named another street address than the one before (0.8.13). */
        int pickupChanges() {
            synchronized (lock) {
                return pickupChanges;
            }
        }

        /** The store's pin in fixed words, for the log (0.7.20): never the address. */
        String pickupPin() {
            synchronized (lock) {
                if (validCoords(pickupLat, pickupLon)) return "found";
                if (pickupAddress.isEmpty()) return "no street address read";
                return pendingPickupGeocode.isEmpty() ? "address read, not found on the map" : "being looked up";
            }
        }

        /**
         * The store's address looked up again while you drive (0.7.20): it was looked up only as Dasher's pickup screen
         * was read, so one lookup that failed left the whole drive without a pin.
         */
        void lookUpPickupAgain(Context context, Runnable onResolved) {
            Fix fix = hasAnyPermission(context) ? currentFix(context) : null;
            synchronized (lock) {
                if (pickupAddress.isEmpty()) pickupAddress = offerAddress;
                if (pickupAddress.isEmpty() || validCoords(pickupLat, pickupLon) || !pendingPickupGeocode.isEmpty()) {
                    return;
                }
                pendingPickupGeocode = pickupAddress;
                requestGeocode(context, pickupAddress, true, fix, generation, onResolved);
            }
        }

        /** Resets customer destination on stacked customer switch while optionally keeping the store pickup anchor. */
        void clearDestination(boolean clearPickupToo) {
            synchronized (lock) {
                generation++;
                destLat = Double.NaN;
                destLon = Double.NaN;
                destAddress = "";
                pendingDestGeocode = "";
                if (clearPickupToo) {
                    pickupLat = Double.NaN;
                    pickupLon = Double.NaN;
                    pickupFromGps = false;
                    pickupAddress = "";
                    pendingPickupGeocode = "";
                    offerAddress = "";
                }
            }
        }

        /** An offer from one store was accepted: where that store is, as the offer said ("" when it did not). */
        boolean isFrom(String address) {
            synchronized (lock) {
                return address != null && !address.isEmpty() && address.equals(offerAddress);
            }
        }

        void acceptedFrom(String address) {
            synchronized (lock) {
                offerAddress = address == null ? "" : address;
            }
        }

        /**
         * A stacked delivery's pickup at another store begins (0.7.79): the last store's place, kept from where you stood
         * in it, is not this one's. {@code address} is this store's, "" when not known; one on {@code labels} is read
         * by the next {@link #observe}. The customer's place stays.
         */
        void nextStore(List<String> labels, String address) {
            synchronized (lock) {
                boolean shown = !pickupStreetAddress(labels).isEmpty();
                offerAddress = address == null ? "" : address;
                // The address on this very screen was taken in already, and the last store's place dropped with it.
                if (shown && !pickupFromGps) return;
                pickupLat = Double.NaN;
                pickupLon = Double.NaN;
                pickupFromGps = false;
                pickupAddress = "";
                pendingPickupGeocode = "";
                generation++;
                if (!validCoords(destLat, destLon)) {
                    destAddress = "";
                    pendingDestGeocode = "";
                }
            }
        }

        /** Clears all in-memory addresses and coordinates and invalidates any in-flight geocoder lookups. */
        void clear() {
            clearDestination(true);
        }

        private Proximity snapshotLocked(boolean anyPerm, boolean precisePerm, boolean bgPerm, Fix fix) {
            boolean hasPickup = validCoords(pickupLat, pickupLon);
            boolean hasDest = validCoords(destLat, destLon);
            double fromPickup = (fix != null && hasPickup)
                    ? distanceMeters(fix.lat, fix.lon, pickupLat, pickupLon) : Double.NaN;
            double toDest = (fix != null && hasDest)
                    ? distanceMeters(fix.lat, fix.lon, destLat, destLon) : Double.NaN;
            boolean geocodingDest = !hasDest && !pendingDestGeocode.isEmpty();
            Proximity shown = new Proximity(anyPerm, precisePerm, bgPerm, fix != null, fix != null && fix.precise,
                    fix == null ? 0f : fix.accuracyMeters, fromPickup, toDest,
                    hasPickup, hasDest, geocodingDest);
            if (fix != null) {
                shown.fixAgeMs = fix.ageMs;
                shown.speedMps = fix.speedMps;
            }
            return shown;
        }

        private void requestGeocode(Context context, String address, boolean forPickup, Fix bias,
                                    long reqGen, Runnable onResolved) {
            if (context == null || address == null || address.isEmpty()) return;
            if (forwardLookup == GEOCODER && !Geocoder.isPresent()) {
                if (forPickup) pendingPickupGeocode = "";
                else pendingDestGeocode = "";
                return;
            }
            Context app = context.getApplicationContext();
            GEOCODE_EXEC.execute(() -> {
                double resolvedLat = Double.NaN;
                double resolvedLon = Double.NaN;
                try {
                    List<Address> found = forwardLookup.find(app, address, bias);
                    if (found != null && !found.isEmpty()) {
                        Address first = found.get(0);
                        if (first != null && first.hasLatitude() && first.hasLongitude()) {
                            double lat = first.getLatitude();
                            double lon = first.getLongitude();
                            if (validCoords(lat, lon) && (bias == null
                                    || distanceMeters(bias.lat, bias.lon, lat, lon) <= MAX_GEOCODE_DISTANCE_METERS)) {
                                resolvedLat = lat;
                                resolvedLon = lon;
                            }
                        }
                    }
                } catch (IOException | RuntimeException unavailable) {
                    // Offline or geocoder unavailable: fall back cleanly to GPS pickup anchor + screen cues.
                }
                boolean updated = false;
                synchronized (lock) {
                    if (reqGen != generation) return;
                    if (forPickup) {
                        if (address.equalsIgnoreCase(pendingPickupGeocode)) pendingPickupGeocode = "";
                        if (!pickupFromGps && validCoords(resolvedLat, resolvedLon)) {
                            pickupLat = resolvedLat;
                            pickupLon = resolvedLon;
                            updated = true;
                        }
                    } else {
                        if (address.equalsIgnoreCase(pendingDestGeocode)) pendingDestGeocode = "";
                        if (validCoords(resolvedLat, resolvedLon)) {
                            destLat = resolvedLat;
                            destLon = resolvedLon;
                            updated = true;
                        }
                    }
                }
                if (updated && onResolved != null) onResolved.run();
            });
        }

        private static boolean sameAddress(String a, String b) {
            if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
            String na = OfferControls.normalize(a);
            String nb = OfferControls.normalize(b);
            return na.equals(nb) || na.startsWith(nb + ",") || nb.startsWith(na + ",");
        }
    }
}
