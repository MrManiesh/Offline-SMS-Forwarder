package com.mrmaniesh.smsforward;

import android.content.Context;
import android.telephony.SubscriptionManager;
import android.text.TextUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evaluates SMS filtering rules (OTP/Banking, keywords, sender whitelist/blacklist),
 * channel routing, OTP extraction, customizable message blocks, and template formatting.
 */
public final class MessageRules {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_OTP_BANKING = 1;
    public static final int FILTER_CUSTOM_KEYWORDS = 2;

    public static final int SENDER_ALL = 0;
    public static final int SENDER_WHITELIST = 1;
    public static final int SENDER_BLACKLIST = 2;

    public static final int ROUTING_USE_SWITCHES = 0;
    public static final int ROUTING_OTP_BOTH_OTHERS_EMAIL = 1;
    public static final int ROUTING_OTP_SMS_OTHERS_EMAIL = 2;

    public static final String DEFAULT_TEMPLATE = "From: {sender}\n{body}";
    public static final String TEMPLATE_SIM_TIME = "[{sim} • {time}] From: {sender}\n{body}";
    public static final String TEMPLATE_DEVICE_DATETIME =
            "From: {sender}\n{body}\n\n{sim} (SubId: {subid})\n{datetime}\n{device}";

    public static final String BLOCK_SENDER = "SENDER";
    public static final String BLOCK_BODY = "BODY";
    public static final String BLOCK_SIM = "SIM";
    public static final String BLOCK_DATETIME = "DATETIME";
    public static final String BLOCK_DEVICE = "DEVICE";
    public static final String BLOCK_OTP = "OTP";

    public static final String DEFAULT_BLOCKS_SPEC =
            "SENDER:1,BODY:1,SIM:0,DATETIME:0,DEVICE:0,OTP:0";

    private static final String[] OTP_BANKING_KEYWORDS = {
            "otp", "one time password", "one-time password", "verification code",
            "verify", "passcode", "security code", "auth code", "2fa", "login code",
            "debited", "credited", "withdrawn", "spent", "transaction", "txn",
            "upi", "bank", "a/c", "acct", "card", "balance", "avl bal", "stmt",
            "neft", "imps", "rtgs", "purchase"
    };

    private static final Pattern OTP_DIGITS_PATTERN = Pattern.compile("(?<!\\d)(\\d{4,8})(?!\\d)");
    private static final Pattern OTP_CONTEXT_PATTERN = Pattern.compile(
            "(?i)\\b(otp|code|pin|passcode|password|verification|verify|auth|2fa|cvv)\\b");

    private MessageRules() {
    }

    public static final class FormatBlock {
        public final String id;
        public final String label;
        public final String snippet;
        public boolean enabled;

        public FormatBlock(String id, String label, String snippet, boolean enabled) {
            this.id = id;
            this.label = label;
            this.snippet = snippet;
            this.enabled = enabled;
        }
    }

    public static final class EvaluationResult {
        public final boolean shouldForward;
        public final boolean forwardViaSms;
        public final boolean forwardViaEmail;
        public final boolean isOtpOrBanking;
        public final String extractedOtp;
        public final String skipReason;

        EvaluationResult(
                boolean shouldForward,
                boolean forwardViaSms,
                boolean forwardViaEmail,
                boolean isOtpOrBanking,
                String extractedOtp,
                String skipReason) {
            this.shouldForward = shouldForward;
            this.forwardViaSms = forwardViaSms;
            this.forwardViaEmail = forwardViaEmail;
            this.isOtpOrBanking = isOtpOrBanking;
            this.extractedOtp = extractedOtp;
            this.skipReason = skipReason;
        }
    }

    public static List<FormatBlock> parseBlocksSpec(String spec) {
        List<FormatBlock> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        if (!TextUtils.isEmpty(spec)) {
            String[] entries = spec.split(",");
            for (String entry : entries) {
                String[] kv = entry.trim().split(":");
                if (kv.length == 0 || TextUtils.isEmpty(kv[0])) {
                    continue;
                }
                String id = kv[0].trim();
                boolean enabled = kv.length > 1 && "1".equals(kv[1].trim());
                FormatBlock block = createBlockById(id, enabled);
                if (block != null && seen.add(id)) {
                    result.add(block);
                }
            }
        }

        // Ensure all known blocks exist even when upgrading from older specs.
        String[] defaults = {
                BLOCK_SENDER, BLOCK_BODY, BLOCK_SIM, BLOCK_DATETIME, BLOCK_DEVICE, BLOCK_OTP
        };
        for (String id : defaults) {
            if (!seen.contains(id)) {
                boolean defaultOn = BLOCK_SENDER.equals(id) || BLOCK_BODY.equals(id);
                FormatBlock block = createBlockById(id, defaultOn);
                if (block != null) {
                    result.add(block);
                }
            }
        }
        return result;
    }

    public static String serializeBlocks(List<FormatBlock> blocks) {
        StringBuilder sb = new StringBuilder();
        for (FormatBlock b : blocks) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(b.id).append(':').append(b.enabled ? '1' : '0');
        }
        return sb.toString();
    }

    public static String buildTemplateFromBlocks(List<FormatBlock> blocks) {
        StringBuilder sb = new StringBuilder();
        for (FormatBlock b : blocks) {
            if (!b.enabled) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(b.snippet);
        }
        return sb.length() == 0 ? DEFAULT_TEMPLATE : sb.toString();
    }

    private static FormatBlock createBlockById(String id, boolean enabled) {
        if (BLOCK_SENDER.equals(id)) {
            return new FormatBlock(BLOCK_SENDER, "Sender ({sender})", "From: {sender}", enabled);
        }
        if (BLOCK_BODY.equals(id)) {
            return new FormatBlock(BLOCK_BODY, "Message Body ({body})", "{body}", enabled);
        }
        if (BLOCK_SIM.equals(id)) {
            return new FormatBlock(BLOCK_SIM, "SIM & SubId ({sim}, {subid})", "{sim} (SubId: {subid})", enabled);
        }
        if (BLOCK_DATETIME.equals(id)) {
            return new FormatBlock(BLOCK_DATETIME, "Date & Time ({datetime})", "{datetime}", enabled);
        }
        if (BLOCK_DEVICE.equals(id)) {
            return new FormatBlock(BLOCK_DEVICE, "Device Name ({device})", "{device}", enabled);
        }
        if (BLOCK_OTP.equals(id)) {
            return new FormatBlock(BLOCK_OTP, "OTP Code ({otp})", "OTP: {otp}", enabled);
        }
        return null;
    }

    public static EvaluationResult evaluate(
            Context context,
            String sender,
            String body,
            SimHelper.IncomingSimInfo simInfo) {
        int simFilter = PrefsHelper.getIncomingSimFilter(context);
        if (!SimHelper.matchesIncomingSimFilter(simFilter, simInfo)) {
            return skip("SIM filter (" + (simInfo != null ? simInfo.label : "unknown") + ")");
        }

        String safeSender = sender == null ? "" : sender.trim();
        String safeBody = body == null ? "" : body;

        // 1. Sender whitelist / blacklist
        int senderMode = PrefsHelper.getSenderFilterMode(context);
        List<String> senderRules = parseCommaList(PrefsHelper.getSenderFilterList(context));
        if (senderMode == SENDER_WHITELIST) {
            if (senderRules.isEmpty() || !matchesAnySender(safeSender, senderRules)) {
                return skip("Sender not in whitelist (" + safeSender + ")");
            }
        } else if (senderMode == SENDER_BLACKLIST) {
            if (!senderRules.isEmpty() && matchesAnySender(safeSender, senderRules)) {
                return skip("Sender blacklisted (" + safeSender + ")");
            }
        }

        // 2. Exclude keywords always block promo/spam matches
        List<String> excludeWords = parseCommaList(PrefsHelper.getExcludeKeywords(context));
        if (!excludeWords.isEmpty() && containsAnyKeyword(safeBody, safeSender, excludeWords)) {
            return skip("Matched exclude keyword");
        }

        // 3. Message filter mode
        String extractedOtp = extractOtpCode(safeBody);
        boolean otpOrBanking = isOtpOrBankingMessage(safeBody, extractedOtp);
        int filterMode = PrefsHelper.getMessageFilterMode(context);
        List<String> includeWords = parseCommaList(PrefsHelper.getIncludeKeywords(context));

        if (filterMode == FILTER_OTP_BANKING) {
            boolean matchesExtraKeyword = !includeWords.isEmpty()
                    && containsAnyKeyword(safeBody, safeSender, includeWords);
            if (!otpOrBanking && !matchesExtraKeyword) {
                return skip("Not OTP or banking SMS");
            }
        } else if (filterMode == FILTER_CUSTOM_KEYWORDS) {
            if (includeWords.isEmpty() || !containsAnyKeyword(safeBody, safeSender, includeWords)) {
                return skip("No custom keyword match");
            }
        } else if (!includeWords.isEmpty()
                && !containsAnyKeyword(safeBody, safeSender, includeWords)) {
            return skip("No include keyword match");
        }

        // 4. Channel routing
        boolean smsActive = PrefsHelper.isSmsChannelEnabled(context)
                && !PrefsHelper.getTargetNumbers(context).isEmpty();
        boolean emailActive = PrefsHelper.isEmailChannelEnabled(context)
                && PrefsHelper.isEmailConfigured(context);

        int routing = PrefsHelper.getChannelRoutingMode(context);
        boolean sendSms;
        boolean sendEmail;

        if (routing == ROUTING_OTP_BOTH_OTHERS_EMAIL) {
            if (otpOrBanking) {
                sendSms = smsActive;
                sendEmail = emailActive;
            } else {
                sendSms = false;
                sendEmail = emailActive;
            }
        } else if (routing == ROUTING_OTP_SMS_OTHERS_EMAIL) {
            if (otpOrBanking) {
                sendSms = smsActive;
                sendEmail = false;
            } else {
                sendSms = false;
                sendEmail = emailActive;
            }
        } else {
            sendSms = smsActive;
            sendEmail = emailActive;
        }

        if (!sendSms && !sendEmail) {
            return skip("No active target for route");
        }

        return new EvaluationResult(true, sendSms, sendEmail, otpOrBanking, extractedOtp, null);
    }

    public static String formatMessage(
            Context context,
            String sender,
            String body,
            String simLabel,
            int subId,
            String extractedOtp) {
        String template = PrefsHelper.getMessageTemplate(context);
        String deviceName = PrefsHelper.getEffectiveDeviceName(context);
        return applyTemplate(template, sender, body, simLabel, subId, deviceName, extractedOtp);
    }

    public static String applyTemplate(
            String template,
            String sender,
            String body,
            String simLabel,
            int subId,
            String deviceName,
            String extractedOtp) {
        String tpl = TextUtils.isEmpty(template) ? DEFAULT_TEMPLATE : template;
        String safeSender = TextUtils.isEmpty(sender) ? "Unknown" : sender.trim();
        String safeBody = body == null ? "" : body;
        String safeSim = TextUtils.isEmpty(simLabel) ? "SIM" : simLabel;
        String safeSubId = subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID && subId >= 0
                ? String.valueOf(subId)
                : "Default";
        String safeDevice = TextUtils.isEmpty(deviceName) ? "Android Device" : deviceName.trim();
        String safeOtp = TextUtils.isEmpty(extractedOtp) ? "" : extractedOtp;

        Date now = new Date();
        String dateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now);
        String timeStr = new SimpleDateFormat("HH:mm:ss", Locale.US).format(now);
        String dateTimeStr = dateStr + " " + timeStr;

        // Clean lines that only exist for {otp} when the incoming SMS has no OTP.
        if (TextUtils.isEmpty(safeOtp) && tpl.contains("{otp}")) {
            String[] lines = tpl.split("\n", -1);
            StringBuilder cleaned = new StringBuilder();
            for (String line : lines) {
                String stripped = line.replace("OTP:", "").replace("{otp}", "").trim();
                if (line.contains("{otp}") && stripped.isEmpty()) {
                    continue;
                }
                if (cleaned.length() > 0) {
                    cleaned.append('\n');
                }
                cleaned.append(line);
            }
            tpl = cleaned.toString();
        }

        String out = tpl
                .replace("{sender}", safeSender)
                .replace("{body}", safeBody)
                .replace("{sim}", safeSim)
                .replace("{subid}", safeSubId)
                .replace("{device}", safeDevice)
                .replace("{datetime}", dateTimeStr)
                .replace("{date}", dateStr)
                .replace("{time}", timeStr)
                .replace("{otp}", safeOtp)
                .trim();

        return TextUtils.isEmpty(out) ? ("From: " + safeSender + "\n" + safeBody) : out;
    }

    public static boolean isOtpOrBankingMessage(String body, String extractedOtp) {
        if (TextUtils.isEmpty(body)) {
            return false;
        }
        String lower = body.toLowerCase(Locale.US);
        for (String kw : OTP_BANKING_KEYWORDS) {
            if (lower.contains(kw)) {
                return true;
            }
        }
        return !TextUtils.isEmpty(extractedOtp) && OTP_CONTEXT_PATTERN.matcher(body).find();
    }

    public static String extractOtpCode(String body) {
        if (TextUtils.isEmpty(body)) {
            return "";
        }
        if (!OTP_CONTEXT_PATTERN.matcher(body).find()) {
            return "";
        }
        Matcher m = OTP_DIGITS_PATTERN.matcher(body);
        if (m.find()) {
            return m.group(1);
        }
        return "";
    }

    public static List<String> parseCommaList(String raw) {
        List<String> items = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) {
            return items;
        }
        String[] parts = raw.split("[,;\\n]+");
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                items.add(trimmed);
            }
        }
        return items;
    }

    private static boolean containsAnyKeyword(String body, String sender, List<String> keywords) {
        String bodyLower = body == null ? "" : body.toLowerCase(Locale.US);
        String senderLower = sender == null ? "" : sender.toLowerCase(Locale.US);
        for (String kw : keywords) {
            String k = kw.toLowerCase(Locale.US);
            if (bodyLower.contains(k) || senderLower.contains(k)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesAnySender(String sender, List<String> rules) {
        String senderLower = sender.toLowerCase(Locale.US);
        String senderDigits = digitsOnly(sender);
        for (String rule : rules) {
            String ruleLower = rule.toLowerCase(Locale.US);
            if (senderLower.equals(ruleLower) || senderLower.contains(ruleLower)) {
                return true;
            }
            String ruleDigits = digitsOnly(rule);
            if (ruleDigits.length() >= 4 && senderDigits.length() >= 4
                    && (senderDigits.endsWith(ruleDigits) || ruleDigits.endsWith(senderDigits))) {
                return true;
            }
        }
        return false;
    }

    private static String digitsOnly(String input) {
        if (TextUtils.isEmpty(input)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isDigit(c)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static EvaluationResult skip(String reason) {
        return new EvaluationResult(false, false, false, false, "", reason);
    }
}
