package com.ahsan.voicereminder;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a spoken sentence (Urdu script, Roman Urdu or English, or a mix)
 * into a reminder time and a task text. Pure Java, no Android classes,
 * so it can be unit-tested anywhere.
 */
public final class ReminderParser {

    public static final class Result {
        public long timeMillis;
        public String task;
        /** true when a clock time or relative time ("10 minute baad") was heard */
        public boolean timeHeard;
        /** true when a day/date was heard */
        public boolean dateHeard;
    }

    // Word boundaries that also work for Urdu letters and combining marks.
    private static final String B1 = "(?<![\\p{L}\\p{M}\\p{N}])";
    private static final String B2 = "(?![\\p{L}\\p{M}\\p{N}])";

    private static final String BAJE = "(?:baje|bjay|bje|bajay|bajey|bajy|baj|bj|بجے|بجی|بج|o'clock|oclock|o clock)";
    /** "baj kar", "bj kr", "baje ke", "bajkar", "بج کر", "بجکر", "بج کے" ... */
    private static final String BAJKAR = "(?:(?:baje|bjay|bje|bajay|bajey|bajy|baj|bj)\\s*(?:kar|kr|ke|kay|kai|kae|k)|bajkar|bajkr|bajke|bjkr|bjke|بجے\\s*(?:کر|کے)|بج\\s*(?:کر|کے)|بجکر|بجکے)";
    private static final String MIN = "(?:minutes|minute|minuts|minut|mins|min|minat|mint|minit|mnt|منٹ)";
    private static final String HOUR = "(?:ghante|ghanta|ghantay|ghantey|gante|ganta|hours|hour|hrs|hr|گھنٹے|گھنٹہ|گھنٹا)";
    private static final String DAYW = "(?:days|day|din|دن)";
    private static final String AFTER = "(?:baad|bad|bd|mein|me|main|later|بعد|میں)";

    private static final Map<String, Integer> NUM = new HashMap<>();
    private static final Map<String, Integer> MONTHS = new HashMap<>();
    private static final Map<String, Integer> WEEKDAYS = new HashMap<>();

    static {
        String[][] nums = {
                {"1", "ek", "aik", "ik", "one", "ایک"},
                {"2", "do", "two", "دو"},
                {"3", "teen", "tin", "three", "تین"},
                {"4", "char", "chaar", "four", "چار"},
                {"5", "panch", "paanch", "panj", "five", "پانچ"},
                {"6", "chhe", "chhay", "che", "chay", "cheh", "chhey", "chey", "six", "چھ", "چھے"},
                {"7", "saat", "sat", "seven", "سات"},
                {"8", "aath", "ath", "aat", "eight", "آٹھ"},
                {"9", "nau", "nao", "nine", "نو"},
                {"10", "das", "dus", "ten", "دس"},
                {"11", "gyarah", "gyara", "giyarah", "giyara", "gyaara", "eleven", "گیارہ"},
                {"12", "barah", "bara", "baara", "baarah", "twelve", "بارہ"},
                {"13", "terah", "tera", "thirteen", "تیرہ"},
                {"14", "chaudah", "chauda", "choda", "chodah", "fourteen", "چودہ"},
                {"15", "pandrah", "pandra", "fifteen", "پندرہ"},
                {"16", "solah", "sola", "sixteen", "سولہ"},
                {"17", "satrah", "satra", "seventeen", "سترہ"},
                {"18", "atharah", "athara", "athaara", "eighteen", "اٹھارہ"},
                {"19", "unnees", "unees", "unis", "unnis", "nineteen", "انیس"},
                {"20", "bees", "bis", "twenty", "بیس"},
                {"21", "ikkees", "ikees", "ikis", "ikkis", "اکیس"},
                {"22", "baees", "bais", "baais", "baees", "بائیس"},
                {"23", "teis", "tais", "teyees", "tayees", "تئیس"},
                {"24", "chaubees", "chobees", "chobis", "chaubis", "چوبیس"},
                {"25", "pachees", "pachchees", "pachis", "pachchis", "پچیس"},
                {"26", "chhabbees", "chabees", "chabbis", "chhabis", "چھبیس"},
                {"27", "sattaees", "satais", "sattais", "ستائیس"},
                {"28", "atthaees", "athais", "athaees", "atthais", "اٹھائیس"},
                {"29", "untees", "untis", "انتیس"},
                {"30", "tees", "tis", "thirty", "تیس"},
                {"31", "iktees", "ikattees", "iktis", "اکتیس"},
                {"32", "battees", "batis", "battis", "بتیس"},
                {"33", "taintees", "tetis", "taintis", "tentis", "تینتیس"},
                {"34", "chauntees", "chontis", "chauntis", "چونتیس"},
                {"35", "paintees", "pentis", "paintis", "painteess", "پینتیس"},
                {"36", "chhattees", "chattis", "chhattis", "چھتیس"},
                {"37", "saintees", "saintis", "sentis", "سینتیس"},
                {"38", "artees", "adtees", "artis", "adtis", "اڑتیس"},
                {"39", "untalees", "untalis", "انتالیس"},
                {"40", "chalees", "chalis", "chaalees", "chaalis", "chalees", "forty", "چالیس"},
                {"41", "iktalees", "iktalis", "اکتالیس"},
                {"42", "bayalees", "byalis", "bayalis", "biyalis", "بیالیس"},
                {"43", "taintalees", "tentalis", "taintalis", "تینتالیس"},
                {"44", "chawalees", "chavalis", "chawalis", "چوالیس"},
                {"45", "paintalees", "pentalis", "paintalis", "paintalis", "پینتالیس"},
                {"46", "chhiyalees", "chiyalis", "chhiyalis", "چھیالیس"},
                {"47", "saintalees", "saintalis", "sentalis", "سینتالیس"},
                {"48", "artalees", "adtalis", "artalis", "adtalees", "اڑتالیس"},
                {"49", "unchaas", "unchas", "انچاس"},
                {"50", "pachaas", "pachas", "fifty", "پچاس"},
                {"51", "ikyavan", "ikawan", "ikyawan", "اکاون"},
                {"52", "baavan", "bawan", "baawan", "باون"},
                {"53", "tirpan", "tarpan", "ترپن"},
                {"54", "chauvan", "chowan", "chauwan", "چون"},
                {"55", "pachpan", "پچپن"},
                {"56", "chhappan", "chappan", "چھپن"},
                {"57", "sattavan", "satawan", "sattawan", "ستاون"},
                {"58", "atthavan", "athawan", "atthawan", "اٹھاون"},
                {"59", "unsath", "unsaath", "انسٹھ"},
        };
        for (String[] row : nums) {
            int v = Integer.parseInt(row[0]);
            for (int i = 1; i < row.length; i++) NUM.put(row[i], v);
        }
        String[][] months = {
                {"0", "january", "jan", "janwari", "janvari", "جنوری"},
                {"1", "february", "feb", "farwari", "farvari", "فروری"},
                {"2", "march", "mar", "maarch", "مارچ"},
                {"3", "april", "apr", "aprail", "اپریل"},
                {"4", "may", "mai", "mayi", "مئی"},
                {"5", "june", "jun", "joon", "جون"},
                {"6", "july", "jul", "julai", "جولائی"},
                {"7", "august", "aug", "agast", "agust", "اگست"},
                {"8", "september", "sep", "sept", "sitambar", "ستمبر"},
                {"9", "october", "oct", "aktubar", "aktoobar", "اکتوبر"},
                {"10", "november", "nov", "nawambar", "navambar", "نومبر"},
                {"11", "december", "dec", "disambar", "december", "دسمبر"},
        };
        for (String[] row : months) {
            int v = Integer.parseInt(row[0]);
            for (int i = 1; i < row.length; i++) MONTHS.put(row[i], v);
        }
        String[][] wd = {
                {"1", "sunday", "itwar", "itwaar", "itvar", "itwaar", "اتوار"},
                {"2", "monday", "pir", "peer", "somwar", "somvar", "پیر", "سوموار"},
                {"3", "tuesday", "mangal", "mangalwar", "منگل"},
                {"4", "wednesday", "budh", "budhwar", "بدھ"},
                {"5", "thursday", "jumerat", "jumeraat", "jumairat", "jumeraat", "جمعرات"},
                {"6", "friday", "juma", "jumma", "jummah", "jumah", "jumay", "jummay", "jumme", "jummey", "jume", "jumey", "جمعہ", "جمعے"},
                {"7", "saturday", "hafta", "hafte", "haftay", "hafty", "sanichar", "ہفتہ", "ہفتے"},
        };
        for (String[] row : wd) {
            int v = Integer.parseInt(row[0]);
            for (int i = 1; i < row.length; i++) WEEKDAYS.put(row[i], v);
        }
    }

    private enum Period { NONE, AM, PM, MORNING, AFTERNOON, EVENING, NIGHT }

    private ReminderParser() {}

    private static String alt(Map<String, Integer> map) {
        // longest first so "jumeraat" wins over "juma"
        java.util.List<String> keys = new java.util.ArrayList<>(map.keySet());
        java.util.Collections.sort(keys, (a, b) -> b.length() - a.length());
        StringBuilder sb = new StringBuilder("(?:");
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) sb.append('|');
            sb.append(Pattern.quote(keys.get(i)));
        }
        return sb.append(')').toString();
    }

    private static Pattern p(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** Hindi (Devanagari) output from some recognisers -> the Roman words the rules already know. */
    private static final String[][] DEVANAGARI = {
            {"बज कर", "bajkar"}, {"बजे कर", "bajkar"}, {"बज के", "bajke"}, {"बजे के", "bajke"},
            {"मिनट में", "minute mein"}, {"घंटे में", "ghante mein"}, {"दिन में", "din mein"},
            {"एक बजे", "1 baje"}, {"दो बजे", "2 baje"}, {"एक घंटे", "1 ghante"}, {"एक घंटा", "1 ghanta"},
            {"दो घंटे", "2 ghante"}, {"दो दिन", "2 din"}, {"एक दिन", "1 din"},
            {"बजकर", "bajkar"}, {"बजके", "bajke"}, {"बजे", "baje"}, {"बज", "baj"}, 
            {"मिनट", "minute"}, {"घंटे", "ghante"}, {"घंटा", "ghanta"}, {"घण्टे", "ghante"}, {"बाद", "baad"}, 
            {"दिन", "din"}, {"परसों", "parson"}, {"कल", "kal"}, {"आज", "aaj"}, {"सुबह", "subah"}, {"दोपहर", "dopahar"},
            {"शाम", "shaam"}, {"रात", "raat"}, {"साढ़े", "saarhe"}, {"सवा", "sawa"}, {"पौने", "paune"}, {"डेढ़", "dedh"},
            {"ढाई", "dhai"}, {"आधे", "aadhe"}, {"आधा", "aadha"}, 
            {"अगले", "agle"}, {"हफ्ते", "hafte"}, {"हफ़्ते", "hafte"}, {"तारीख", "tareekh"}, {"तारीख़", "tareekh"},
            {"सोमवार", "monday"}, {"मंगलवार", "tuesday"}, {"बुधवार", "wednesday"}, {"गुरुवार", "thursday"},
            {"वीरवार", "thursday"}, {"शुक्रवार", "friday"}, {"जुम्मे", "jumme"}, {"शनिवार", "saturday"}, {"रविवार", "sunday"},
            {"इतवार", "itwar"}, {"जनवरी", "january"}, {"फरवरी", "february"}, {"मार्च", "march"}, {"अप्रैल", "april"},
            {"मई", "may"}, {"जून", "june"}, {"जुलाई", "july"}, {"अगस्त", "august"}, {"सितंबर", "september"},
            {"अक्टूबर", "october"}, {"नवंबर", "november"}, {"दिसंबर", "december"},
            {"तीन", "teen"}, {"चार", "char"}, {"पांच", "paanch"}, {"पाँच", "paanch"},
            {"छह", "chhe"}, {"छः", "chhe"}, {"छे", "chhe"}, {"सात", "saat"}, {"आठ", "aath"}, {"नौ", "nau"}, {"दस", "das"},
            {"ग्यारह", "gyarah"}, {"बारह", "barah"}, {"तेरह", "terah"}, {"चौदह", "chaudah"}, {"पंद्रह", "pandrah"},
            {"सोलह", "solah"}, {"सत्रह", "satrah"}, {"अठारह", "atharah"}, {"उन्नीस", "unnees"}, {"बीस", "bees"},
            {"इक्कीस", "ikkees"}, {"बाईस", "baees"}, {"तेईस", "teis"}, {"चौबीस", "chaubees"}, {"पच्चीस", "pachees"},
            {"छब्बीस", "chhabbees"}, {"सत्ताईस", "sattaees"}, {"अट्ठाईस", "atthaees"}, {"उनतीस", "untees"}, {"तीस", "tees"},
            {"इकतीस", "iktees"}, {"बत्तीस", "battees"}, {"तैंतीस", "taintees"}, {"चौंतीस", "chauntees"}, {"पैंतीस", "paintees"},
            {"छत्तीस", "chhattees"}, {"सैंतीस", "saintees"}, {"अड़तीस", "artees"}, {"उनतालीस", "untalees"},
            {"चालीस", "chalees"}, {"इकतालीस", "iktalees"}, {"बयालीस", "bayalees"}, {"तैंतालीस", "taintalees"},
            {"चवालीस", "chawalees"}, {"पैंतालीस", "paintalees"}, {"छियालीस", "chhiyalees"}, {"सैंतालीस", "saintalees"},
            {"अड़तालीस", "artalees"}, {"उनचास", "unchaas"}, {"पचास", "pachaas"}, {"इक्यावन", "ikyavan"}, {"बावन", "baavan"},
            {"तिरपन", "tirpan"}, {"चौवन", "chauvan"}, {"पचपन", "pachpan"}, {"छप्पन", "chhappan"}, {"सत्तावन", "sattavan"},
            {"अट्ठावन", "atthavan"}, {"उनसठ", "unsath"},
    };
    private static final Pattern[] DEV_PATTERNS = new Pattern[DEVANAGARI.length];
    static {
        // longest first, NFC so "ढ़" written either way matches
        java.util.Arrays.sort(DEVANAGARI, (x, y) -> y[0].length() - x[0].length());
        for (int i = 0; i < DEVANAGARI.length; i++) {
            DEVANAGARI[i][0] = java.text.Normalizer.normalize(DEVANAGARI[i][0], java.text.Normalizer.Form.NFC);
            DEV_PATTERNS[i] = Pattern.compile("(?<![\\p{L}\\p{M}])" + Pattern.quote(DEVANAGARI[i][0]) + "(?![\\p{L}\\p{M}])");
        }
    }

    private static boolean hasDevanagari(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') return true;
        }
        return false;
    }

    private static String normalize(String s) {
        s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC);
        if (hasDevanagari(s)) {
            for (int i = 0; i < DEVANAGARI.length; i++) {
                s = DEV_PATTERNS[i].matcher(s).replaceAll(" " + DEVANAGARI[i][1] + " ");
            }
        }
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= '\u0966' && c <= '\u096F') sb.append((char) ('0' + (c - '\u0966')));      // Devanagari digits
            else if (c == '\u0964' || c == '\u0965') sb.append(' ');                              // । ॥
            else if (c >= '\u06F0' && c <= '\u06F9') sb.append((char) ('0' + (c - '\u06F0')));      // Urdu digits
            else if (c >= '\u0660' && c <= '\u0669') sb.append((char) ('0' + (c - '\u0660'))); // Arabic digits
            else if (c == '\u06D4' || c == '\u060C' || c == '\u061F' || c == ',' || c == '!' || c == '?' || c == ';')
                sb.append(' ');
            else sb.append(c);
        }
        String out = sb.toString().toLowerCase(Locale.ROOT);
        out = out.replace("a.m.", "am").replace("p.m.", "pm").replace("a. m.", "am").replace("p. m.", "pm");
        // sentence-ending dots (not between digits)
        out = out.replaceAll("(?<!\\d)\\.|\\.(?!\\d)", " ");
        return " " + out.replaceAll("\\s+", " ").trim() + " ";
    }

    /** Blank out the matched region so it is not used twice and not left in the task. */
    private static String blank(String w, Matcher m) {
        StringBuilder sb = new StringBuilder(w);
        for (int i = m.start(); i < m.end(); i++) sb.setCharAt(i, ' ');
        return sb.toString();
    }

    public static Result parse(String input, Calendar now) {
        if (input == null) return null;
        String w = normalize(input);

        // 1) number words -> digits, only where they are clearly part of a time
        //    ("nau baj kar chalees minute", "nine forty pm", "paanch baje", "نو بج کر چالیس منٹ")
        w = numberWordsToDigits(w);
        Matcher m;

        // 2) Urdu fractions: saarhe 5 -> 5:30, sawa 5 -> 5:15, paune 5 -> 4:45, dedh -> 1:30, dhai -> 2:30
        w = replaceFraction(w, "(?:saarhe|sarhe|saadhe|sadhe|sarhay|saray|saare|ساڑھے)", 0, 30);
        w = replaceFraction(w, "(?:sawa|sava|swa|سوا)", 0, 15);
        w = replaceFraction(w, "(?:paune|pone|ponay|paunay|pon|پونے)", -1, 45);
        w = p(B1 + "(?:dedh|deedh|derh|ڈیڑھ)" + B2).matcher(w).replaceAll(" 1:30 ");
        w = p(B1 + "(?:dhai|dhaai|dhaayi|arhai|adhai|ڈھائی)" + B2).matcher(w).replaceAll(" 2:30 ");

        // 3) clock time with minutes said separately -> "H:MM baje"
        //    "9 baj kar 40 minute", "9 bj kr 40 min", "9 baje 40 minute", "9 بج کر 40 منٹ"
        m = p(B1 + "(\\d{1,2})\\s*" + BAJKAR + "\\s*(\\d{1,2})\\s*(?:" + MIN + ")?" + B2).matcher(w);
        w = toClock(m);
        m = p(B1 + "(\\d{1,2})\\s*" + BAJE + "\\s*(\\d{1,2})\\s*" + MIN + B2).matcher(w);
        w = toClock(m);
        //    "940 pm", "at 1130", "940 baje" (recogniser wrote nine-forty as one number)
        m = p(B1 + "(at\\s+)?(\\d{1,2})(\\d{2})" + B2 + "(?=(\\s*(?:am|pm|" + BAJE + ")" + B2 + ")?)").matcher(w);
        {
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                boolean ok = m.group(1) != null || (m.group(4) != null && !m.group(4).isEmpty());
                int h = Integer.parseInt(m.group(2)), mi = Integer.parseInt(m.group(3));
                String rep = (ok && h >= 1 && h <= 12 && mi <= 59)
                        ? (m.group(1) != null ? " at " : " ") + h + ":" + m.group(3) + " "
                        : m.group();
                m.appendReplacement(sb, Matcher.quoteReplacement(rep));
            }
            m.appendTail(sb);
            w = sb.toString();
        }
        //    "9 40 pm", "9 40 baje", "9 40 pe" (recogniser dropped the colon)
        m = p(B1 + "(\\d{1,2})\\s+(\\d{2})(?=\\s*(?:am|pm|" + BAJE + "|par|pe|pr|per|پر|ko|کو|on)" + B2 + ")").matcher(w);
        w = toClock(m);

        long relMinutes = -1;
        int relDays = 0;
        boolean hasRelDays = false;

        // 4) relative times
        m = p(B1 + "(?:in|after)?\\s*(?:aadha|aadhe|adha|adhe|aadhay|آدھا|آدھے|half an|half)\\s*" + HOUR + "\\s*" + AFTER + "?" + B2).matcher(w);
        if (m.find()) { relMinutes = 30; w = blank(w, m); }
        if (relMinutes < 0) {
            m = p(B1 + "(in|after)?\\s*(\\d+(?:\\.5)?)\\s*" + HOUR + "\\s*(?:(?:aur|and|اور)\\s*(\\d+)\\s*" + MIN + "\\s*)?(" + AFTER + ")?" + B2).matcher(w);
            while (m.find()) {
                if (m.group(1) == null && m.group(4) == null) continue;
                relMinutes = Math.round(Double.parseDouble(m.group(2)) * 60);
                if (m.group(3) != null) relMinutes += Integer.parseInt(m.group(3));
                w = blank(w, m);
                break;
            }
        }
        if (relMinutes < 0) {
            m = p(B1 + "(in|after)?\\s*(\\d+)\\s*" + MIN + "\\s*(" + AFTER + ")?" + B2).matcher(w);
            while (m.find()) {
                if (m.group(1) == null && m.group(3) == null) continue;
                relMinutes = Integer.parseInt(m.group(2));
                w = blank(w, m);
                break;
            }
        }
        m = p(B1 + "(in|after)?\\s*(\\d+)\\s*" + DAYW + "\\s*(" + AFTER + ")?" + B2).matcher(w);
        while (m.find()) {
            if (m.group(1) == null && m.group(3) == null) continue;
            relDays = Integer.parseInt(m.group(2));
            hasRelDays = true;
            w = blank(w, m);
            break;
        }

        // 5) explicit dates
        int exDay = -1, exMonth = -1, exYear = -1;
        String monthAlt = alt(MONTHS);
        m = p(B1 + "(\\d{1,2})(?:st|nd|rd|th)?\\s*(?:tareekh|tarikh|tarik|تاریخ|of)?\\s*(" + monthAlt + ")" + B2 + "(?:\\s*(20\\d\\d))?").matcher(w);
        if (m.find()) {
            exDay = Integer.parseInt(m.group(1));
            exMonth = MONTHS.get(m.group(2).toLowerCase(Locale.ROOT));
            if (m.group(3) != null) exYear = Integer.parseInt(m.group(3));
            w = blank(w, m);
        } else {
            m = p(B1 + "(" + monthAlt + ")\\s*(\\d{1,2})(?:st|nd|rd|th)?" + B2 + "(?:\\s*(20\\d\\d))?").matcher(w);
            if (m.find()) {
                exMonth = MONTHS.get(m.group(1).toLowerCase(Locale.ROOT));
                exDay = Integer.parseInt(m.group(2));
                if (m.group(3) != null) exYear = Integer.parseInt(m.group(3));
                w = blank(w, m);
            } else {
                m = p(B1 + "(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?" + B2).matcher(w);
                if (m.find()) {
                    exDay = Integer.parseInt(m.group(1));
                    exMonth = Integer.parseInt(m.group(2)) - 1;
                    if (m.group(3) != null) {
                        exYear = Integer.parseInt(m.group(3));
                        if (exYear < 100) exYear += 2000;
                    }
                    w = blank(w, m);
                } else {
                    m = p(B1 + "(\\d{1,2})\\s*(?:tareekh|tarikh|tarik|تاریخ)" + B2).matcher(w);
                    if (m.find()) {
                        exDay = Integer.parseInt(m.group(1));
                        w = blank(w, m);
                    }
                }
            }
        }
        if (exMonth > 11 || exDay > 31 || exDay == 0) { exDay = -1; exMonth = -1; exYear = -1; }

        // 6) day words
        int dayOffset = -1;
        int weekday = -1;
        Period period = Period.NONE;

        m = p(B1 + "(?:agle|agly|aglay|next|اگلے)\\s*(?:hafte|haftay|hafty|week|ہفتے)" + B2).matcher(w);
        if (m.find()) { dayOffset = 7; w = blank(w, m); }
        m = p(B1 + "(?:day after tomorrow|parson|parso|parsoon|parsun|پرسوں)" + B2).matcher(w);
        if (dayOffset < 0 && m.find()) { dayOffset = 2; w = blank(w, m); }
        m = p(B1 + "tonight" + B2).matcher(w);
        if (dayOffset < 0 && m.find()) { dayOffset = 0; period = Period.NIGHT; w = blank(w, m); }
        m = p(B1 + "(?:tomorrow|tmrw|kal|kl|کل)" + B2).matcher(w);
        if (dayOffset < 0 && m.find()) { dayOffset = 1; w = blank(w, m); }
        m = p(B1 + "(?:today|aaj|aj|آج)" + B2).matcher(w);
        if (dayOffset < 0 && m.find()) { dayOffset = 0; w = blank(w, m); }
        m = p(B1 + "(?:agle|agly|aglay|next|اگلے|is|this|iss|اس|on)?\\s*(" + alt(WEEKDAYS) + ")\\s*(?:ko|کو|wale|wala|والے)?" + B2).matcher(w);
        if (dayOffset < 0 && exDay < 0 && m.find()) {
            weekday = WEEKDAYS.get(m.group(1).toLowerCase(Locale.ROOT));
            w = blank(w, m);
        }

        // 7) clock time
        int hour = -1, minute = 0;
        m = p(B1 + "(?:at\\s*)?(\\d{1,2})[:.](\\d{2})\\s*(am|pm)?\\s*(?:" + BAJE + ")?(?:\\s*(am|pm))?" + B2).matcher(w);
        if (m.find()) {
            hour = Integer.parseInt(m.group(1));
            minute = Integer.parseInt(m.group(2));
            String ap = m.group(3) != null ? m.group(3) : m.group(4);
            if (ap != null) period = ap.equals("am") ? Period.AM : Period.PM;
            w = blank(w, m);
        } else {
            m = p(B1 + "(?:at\\s*)?(\\d{1,2})\\s*(am|pm)" + B2).matcher(w);
            if (m.find()) {
                hour = Integer.parseInt(m.group(1));
                period = m.group(2).equals("am") ? Period.AM : Period.PM;
                w = blank(w, m);
            } else {
                m = p(B1 + "(?:at\\s*)?(\\d{1,2})\\s*" + BAJE + B2).matcher(w);
                if (m.find()) {
                    hour = Integer.parseInt(m.group(1));
                    w = blank(w, m);
                } else {
                    m = p(B1 + "at\\s+(\\d{1,2})" + B2).matcher(w);
                    if (m.find()) {
                        hour = Integer.parseInt(m.group(1));
                        w = blank(w, m);
                    }
                }
            }
        }
        if (hour > 23 || minute > 59) { hour = -1; minute = 0; }

        // 8) part of day
        if (period == Period.NONE || period == Period.NIGHT) {
            Period found = Period.NONE;
            m = p(B1 + "(?:subah|subha|subh|subeh|sobah|sbah|morning|صبح)\\s*(?:ko|کو|ke|کے)?" + B2).matcher(w);
            if (m.find()) { found = Period.MORNING; w = blank(w, m); }
            m = p(B1 + "(?:dopahar|dopehar|dopahr|dophar|dupehar|dupahar|dopher|afternoon|noon|دوپہر)\\s*(?:ko|کو|ke|کے)?" + B2).matcher(w);
            if (m.find()) { found = Period.AFTERNOON; w = blank(w, m); }
            m = p(B1 + "(?:shaam|sham|shām|evening|شام)\\s*(?:ko|کو|ke|کے)?" + B2).matcher(w);
            if (m.find()) { found = Period.EVENING; w = blank(w, m); }
            m = p(B1 + "(?:raat|rat|night|رات)\\s*(?:ko|کو|ke|کے)?" + B2).matcher(w);
            if (m.find()) { found = Period.NIGHT; w = blank(w, m); }
            if (found != Period.NONE) period = found;
        }

        Result r = new Result();
        r.task = cleanTask(w, input);
        Calendar c = (Calendar) now.clone();
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);

        if (relMinutes >= 0 && hour < 0) {
            c.setTimeInMillis(now.getTimeInMillis() + relMinutes * 60_000L);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            if (hasRelDays) c.add(Calendar.DAY_OF_YEAR, relDays);
            r.timeHeard = true;
            r.dateHeard = hasRelDays;
            r.timeMillis = c.getTimeInMillis();
            return r;
        }

        boolean dayGiven = dayOffset >= 0 || exDay > 0 || weekday > 0 || hasRelDays;
        if (hour < 0 && period == Period.NONE && !dayGiven) return null; // nothing understood

        // the date
        if (exDay > 0) {
            if (exMonth >= 0) c.set(Calendar.MONTH, exMonth);
            if (exYear > 0) c.set(Calendar.YEAR, exYear);
            c.set(Calendar.DAY_OF_MONTH, Math.min(exDay, c.getActualMaximum(Calendar.DAY_OF_MONTH)));
        } else if (dayOffset >= 0) {
            c.add(Calendar.DAY_OF_YEAR, dayOffset);
        } else if (weekday > 0) {
            int diff = (weekday - c.get(Calendar.DAY_OF_WEEK) + 7) % 7;
            c.add(Calendar.DAY_OF_YEAR, diff);
        }
        if (hasRelDays) c.add(Calendar.DAY_OF_YEAR, relDays);

        // the time
        int h, mi = minute;
        if (hour >= 0) {
            h = hour;
            switch (period) {
                case AM:
                case MORNING:
                    if (h == 12) h = 0;
                    break;
                case PM:
                case EVENING:
                    if (h < 12) h += 12;
                    break;
                case AFTERNOON:
                    if (h >= 1 && h <= 7) h += 12;
                    break;
                case NIGHT:
                    if (h >= 6 && h <= 11) h += 12;
                    else if (h == 12) { h = 0; if (dayOffset >= 0 || weekday > 0 || exDay > 0) c.add(Calendar.DAY_OF_YEAR, 1); }
                    else if (h <= 4 && dayOffset == 0) c.add(Calendar.DAY_OF_YEAR, 1); // "aaj raat 2 baje"
                    break;
                default:
                    if (h >= 1 && h <= 6) h += 12;       // "5 baje" usually means evening
                    else if (h >= 7 && h <= 11 && !dayGiven) {
                        // choose the next of 7 am / 7 pm
                        Calendar t = (Calendar) c.clone();
                        t.set(Calendar.HOUR_OF_DAY, h);
                        t.set(Calendar.MINUTE, mi);
                        if (!t.after(now)) h += 12;
                    }
            }
            r.timeHeard = true;
        } else {
            switch (period) {
                case MORNING: h = 9; break;
                case AFTERNOON: h = 14; break;
                case EVENING: h = 18; break;
                case NIGHT: h = 21; break;
                default: h = 9;
            }
            mi = 0;
            r.timeHeard = period != Period.NONE;
        }
        c.set(Calendar.HOUR_OF_DAY, h);
        c.set(Calendar.MINUTE, mi);

        // keep it in the future
        if (!c.after(now)) {
            if (exDay > 0 && exYear < 0 && exMonth >= 0) c.add(Calendar.YEAR, 1);
            else if (exDay > 0 && exMonth < 0) c.add(Calendar.MONTH, 1);
            else if (weekday > 0) c.add(Calendar.DAY_OF_YEAR, 7);
            else if (!dayGiven) c.add(Calendar.DAY_OF_YEAR, 1);
        }
        r.dateHeard = dayGiven;
        r.timeMillis = c.getTimeInMillis();
        return r;
    }

    /** Rewrites each match (hour group 1, minute group 2) as " H:MM baje ". */
    private static String toClock(Matcher m) {
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int h = Integer.parseInt(m.group(1));
            int mi = Integer.parseInt(m.group(2));
            String rep = (h <= 23 && mi <= 59)
                    ? " " + h + ":" + String.format(Locale.ROOT, "%02d", mi) + " baje "
                    : m.group();
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    // short words that also mean something else ("kar do", "aik kaam") -> only converted right before a time unit
    private static final java.util.Set<String> RISKY = new java.util.HashSet<>(java.util.Arrays.asList(
            "do", "دو", "ek", "aik", "ik", "ایک", "sat", "tin", "ath", "aat", "che", "sola", "tera", "tis", "bis",
            "one", "chon", "چون", "نو", "nao"));

    private static String numberWordsToDigits(String w) {
        String numAlt = alt(NUM);
        // English "forty five" / "forty-five" -> 45
        Matcher m = p(B1 + "(twenty|thirty|forty|fifty)[\\s-]+(one|two|three|four|five|six|seven|eight|nine)" + B2).matcher(w);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int v = NUM.get(m.group(1).toLowerCase(Locale.ROOT)) + NUM.get(m.group(2).toLowerCase(Locale.ROOT));
            m.appendReplacement(sb, String.valueOf(v));
        }
        m.appendTail(sb);
        w = sb.toString();

        String unit = "(?:" + BAJKAR + "|" + BAJE + "|" + HOUR + "|" + MIN + "|" + DAYW + "|am|pm)";
        // a) number word right before a unit: "nau baje", "chalees minute", "forty pm"
        // b) number word right after "baj kar"/"baje": "baj kar chalees", "baje paintalees"
        // c) number word right before another number + unit: "nine 40 pm" (after a/b have run)
        for (int pass = 0; pass < 3; pass++) {
            m = p(B1 + "(" + numAlt + ")(?=\\s+" + unit + B2 + ")").matcher(w);
            sb = new StringBuffer();
            while (m.find()) m.appendReplacement(sb, String.valueOf(NUM.get(m.group(1).toLowerCase(Locale.ROOT))));
            m.appendTail(sb);
            w = sb.toString();

            m = p("(" + BAJKAR + "|" + BAJE + ")(\\s+)(" + numAlt + ")" + B2).matcher(w);
            sb = new StringBuffer();
            while (m.find()) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + m.group(2)
                        + NUM.get(m.group(3).toLowerCase(Locale.ROOT))));
            }
            m.appendTail(sb);
            w = sb.toString();

            m = p(B1 + "(" + numAlt + ")(?=\\s+\\d{1,2}\\s*(?:" + unit + "|:))").matcher(w);
            sb = new StringBuffer();
            while (m.find()) {
                String word = m.group(1).toLowerCase(Locale.ROOT);
                m.appendReplacement(sb, RISKY.contains(word) ? Matcher.quoteReplacement(m.group(1))
                        : String.valueOf(NUM.get(word)));
            }
            m.appendTail(sb);
            w = sb.toString();
        }
        // "at nine" (English)
        m = p(B1 + "at\\s+(" + numAlt + ")" + B2).matcher(w);
        sb = new StringBuffer();
        while (m.find()) {
            String word = m.group(1).toLowerCase(Locale.ROOT);
            m.appendReplacement(sb, "at " + NUM.get(word));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String replaceFraction(String w, String word, int hourDelta, int minutes) {
        Matcher m = p(B1 + word + "\\s*(\\d{1,2})" + B2).matcher(w);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int h = Integer.parseInt(m.group(1)) + hourDelta;
            if (h <= 0) h += 12;
            m.appendReplacement(sb, " " + h + ":" + minutes + " ");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static final Pattern FILLER_PHRASES = p(B1 + "(?:remind me to|remind me|reminder set karo|set a reminder (?:to|for)|set reminder (?:to|for)|set a reminder|set reminder|reminder lagao|reminder laga do|reminder|yaad dila dena|yaad dila do|yaad dilana|yaad dilao|yaad karwana|yaad karwa dena|yad dila dena|yad dilana|یاد دلا دینا|یاد دلانا|یاد دلا دو|یاد کروانا|ریمائنڈر|याद दिलाना|याद दिला देना|याद दिला दो|रिमाइंडर)" + B2);
    private static final Pattern EDGE_WORDS = p("^(?:mujhe|mujhay|mujhy|muje|mjhe|ko|ke|ki|ka|par|pe|pr|at|on|by|to|for|and|aur|se|baje|bje|please|plz|hai|he|hy|ha|ہے|مجھے|کو|کے|کی|کا|پر|سے|اور|بجے|that|i have to|i need to|have to|need to|को|के|की|का|पर|पे|से|और|है|मुझे|याद|दिलाना|दिला|दो|देना|कि|ki|کہ)$");

    private static String cleanTask(String w, String original) {
        String t = FILLER_PHRASES.matcher(w).replaceAll(" ");
        t = t.replaceAll("\\s+", " ").trim();
        String[] words = t.isEmpty() ? new String[0] : t.split(" ");
        int a = 0, b = words.length;
        boolean changed = true;
        while (changed && a < b) {
            changed = false;
            if (EDGE_WORDS.matcher(words[a]).matches()) { a++; changed = true; }
            if (a < b && EDGE_WORDS.matcher(words[b - 1]).matches()) { b--; changed = true; }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = a; i < b; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(words[i]);
        }
        String out = sb.toString().trim();
        if (out.isEmpty()) out = "Reminder";
        else {
            // restore the speaker's original capitalisation ("ali" -> "Ali")
            String[] orig = original.split("\\s+");
            String[] mine = out.split(" ");
            for (int i = 0; i < mine.length; i++) {
                for (String o : orig) {
                    String oc = o.replaceAll("[.,!?;]+$", "");
                    if (oc.equalsIgnoreCase(mine[i])) { mine[i] = oc; break; }
                }
            }
            out = String.join(" ", mine);
        }
        if (!out.isEmpty()) out = out.substring(0, 1).toUpperCase(Locale.ROOT) + out.substring(1);
        return out;
    }
}
