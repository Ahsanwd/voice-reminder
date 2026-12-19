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

    private static final String BAJE = "(?:baje|bjay|bje|bajay|bajey|baj|bajy|بجے|بجی|o'clock|oclock|o clock)";
    private static final String MIN = "(?:minutes|minute|mins|min|minat|mint|minit|منٹ)";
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
                {"4", "char", "chaar", "chār", "four", "چار"},
                {"5", "panch", "paanch", "panj", "five", "پانچ"},
                {"6", "chhe", "chhay", "che", "chay", "cheh", "chhey", "six", "چھ", "چھے"},
                {"7", "saat", "sat", "seven", "سات"},
                {"8", "aath", "ath", "aat", "eight", "آٹھ"},
                {"9", "nau", "nao", "nine", "نو"},
                {"10", "das", "dus", "ten", "دس"},
                {"11", "gyarah", "gyara", "giyarah", "giyara", "eleven", "گیارہ"},
                {"12", "barah", "bara", "baara", "baarah", "twelve", "بارہ"},
                {"15", "pandrah", "pandra", "fifteen", "پندرہ"},
                {"20", "bees", "twenty", "بیس"},
                {"30", "tees", "thirty", "تیس"},
                {"45", "paintalis", "pentalis", "forty five", "fortyfive", "پینتالیس"},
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

    private static String normalize(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= '\u06F0' && c <= '\u06F9') sb.append((char) ('0' + (c - '\u06F0')));      // Urdu digits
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

        // 1) number words directly before a time unit -> digits ("paanch baje" -> "5 baje")
        Matcher m = p(B1 + "(" + alt(NUM) + ")\\s+(" + BAJE + "|" + HOUR + "|" + MIN + "|" + DAYW + ")" + B2).matcher(w);
        StringBuffer sbuf = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sbuf, NUM.get(m.group(1).toLowerCase(Locale.ROOT)) + " " + Matcher.quoteReplacement(m.group(2)));
        }
        m.appendTail(sbuf);
        w = sbuf.toString();

        // 2) Urdu fractions: saarhe 5 -> 5:30, sawa 5 -> 5:15, paune 5 -> 4:45, dedh -> 1:30, dhai -> 2:30
        w = replaceFraction(w, "(?:saarhe|sarhe|saadhe|sadhe|sarhay|saray|saare|ساڑھے)", 0, 30);
        w = replaceFraction(w, "(?:sawa|sava|swa|سوا)", 0, 15);
        w = replaceFraction(w, "(?:paune|pone|ponay|paunay|pon|پونے)", -1, 45);
        w = p(B1 + "(?:dedh|deedh|derh|ڈیڑھ)" + B2).matcher(w).replaceAll(" 1:30 ");
        w = p(B1 + "(?:dhai|dhaai|dhaayi|arhai|adhai|ڈھائی)" + B2).matcher(w).replaceAll(" 2:30 ");

        // 3) "5 baj kar 10 minute" -> "5:10 baje"
        m = p(B1 + "(\\d{1,2})\\s*(?:baj\\s*kar|bajkar|baj ke|بج\\s*کر)\\s*(\\d{1,2})\\s*(?:" + MIN + ")?" + B2).matcher(w);
        sbuf = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sbuf, " " + m.group(1) + ":" + String.format(Locale.ROOT, "%02d", Integer.parseInt(m.group(2))) + " baje ");
        }
        m.appendTail(sbuf);
        w = sbuf.toString();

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
        m = p(B1 + "(?:at\\s*)?(\\d{1,2})[:.](\\d{2})\\s*(am|pm)?\\s*(?:" + BAJE + ")?" + B2).matcher(w);
        if (m.find()) {
            hour = Integer.parseInt(m.group(1));
            minute = Integer.parseInt(m.group(2));
            if (m.group(3) != null) period = m.group(3).equals("am") ? Period.AM : Period.PM;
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

    private static final Pattern FILLER_PHRASES = p(B1 + "(?:remind me to|remind me|reminder set karo|set a reminder (?:to|for)|set reminder (?:to|for)|set a reminder|set reminder|reminder lagao|reminder laga do|reminder|yaad dila dena|yaad dila do|yaad dilana|yaad dilao|yaad karwana|yaad karwa dena|yad dila dena|yad dilana|یاد دلا دینا|یاد دلانا|یاد دلا دو|یاد کروانا|ریمائنڈر)" + B2);
    private static final Pattern EDGE_WORDS = p("^(?:mujhe|mujhay|mujhy|muje|mjhe|ko|ke|ki|ka|par|pe|pr|at|on|by|to|for|and|aur|se|baje|bje|please|plz|hai|he|hy|ha|ہے|مجھے|کو|کے|کی|کا|پر|سے|اور|بجے|that|i have to|i need to|have to|need to)$");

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
        if (out.isEmpty()) out = original.trim();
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
