package com.mrmaniesh.smsforward;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.SmsManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.text.TextUtils;

import java.util.Collections;
import java.util.List;

/**
 * Dual-SIM helper for detecting incoming SIM slot/subscription from SMS intents,
 * formatting human-readable SIM labels, and resolving SmsManager for a chosen SIM.
 */
public final class SimHelper {

    public static final int INCOMING_SIM_ALL = 0;
    public static final int INCOMING_SIM_1 = 1;
    public static final int INCOMING_SIM_2 = 2;

    public static final int OUTGOING_SIM_DEFAULT = -1;
    public static final int OUTGOING_SIM_SAME_AS_INCOMING = -2;
    public static final int OUTGOING_SIM_1 = 1;
    public static final int OUTGOING_SIM_2 = 2;

    private SimHelper() {
    }

    public static final class IncomingSimInfo {
        public final int subscriptionId;
        public final int slotNumber; // 1-based (1 or 2), or -1 if unknown
        public final String label;

        IncomingSimInfo(int subscriptionId, int slotNumber, String label) {
            this.subscriptionId = subscriptionId;
            this.slotNumber = slotNumber;
            this.label = label;
        }
    }

    public static IncomingSimInfo extractIncomingSim(Context context, Intent intent) {
        int subId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;
        int slotIndex = -1;

        if (intent != null) {
            subId = intent.getIntExtra(
                    SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
                    SubscriptionManager.INVALID_SUBSCRIPTION_ID);
            if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                subId = intent.getIntExtra("subscription", SubscriptionManager.INVALID_SUBSCRIPTION_ID);
            }

            slotIndex = intent.getIntExtra("slot", -1);
            if (slotIndex < 0) {
                slotIndex = intent.getIntExtra("simSlot", -1);
            }
            if (slotIndex < 0 && subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                int derivedSlot = SubscriptionManager.getSlotIndex(subId);
                if (derivedSlot >= 0) {
                    slotIndex = derivedSlot;
                }
            }
        }

        int slotNumber = slotIndex >= 0 ? (slotIndex + 1) : -1;
        String carrier = findCarrierLabel(context, subId, slotIndex);
        String label;
        if (slotNumber > 0 && !TextUtils.isEmpty(carrier)) {
            label = "SIM " + slotNumber + " (" + carrier + ")";
        } else if (slotNumber > 0) {
            label = "SIM " + slotNumber;
        } else if (!TextUtils.isEmpty(carrier)) {
            label = carrier;
        } else {
            label = "SIM";
        }

        return new IncomingSimInfo(subId, slotNumber, label);
    }

    public static boolean matchesIncomingSimFilter(int filterMode, IncomingSimInfo simInfo) {
        if (filterMode == INCOMING_SIM_ALL || simInfo == null) {
            return true;
        }
        if (simInfo.slotNumber <= 0) {
            // If device OEM did not attach slot metadata, don't silently drop messages.
            return true;
        }
        if (filterMode == INCOMING_SIM_1) {
            return simInfo.slotNumber == 1;
        }
        if (filterMode == INCOMING_SIM_2) {
            return simInfo.slotNumber == 2;
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    public static SmsManager getSmsManagerForOutgoing(Context context, int incomingSubId) {
        int mode = PrefsHelper.getOutgoingSimMode(context);
        int targetSubId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;

        if (mode == OUTGOING_SIM_SAME_AS_INCOMING) {
            targetSubId = incomingSubId;
        } else if (mode == OUTGOING_SIM_1) {
            targetSubId = findSubscriptionIdForSlot(context, 0);
        } else if (mode == OUTGOING_SIM_2) {
            targetSubId = findSubscriptionIdForSlot(context, 1);
        }

        if (targetSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID && targetSubId >= 0) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SmsManager base = context.getSystemService(SmsManager.class);
                if (base != null) {
                    return base.createForSubscriptionId(targetSubId);
                }
            }
            return SmsManager.getSmsManagerForSubscriptionId(targetSubId);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager manager = context.getSystemService(SmsManager.class);
            if (manager != null) {
                return manager;
            }
        }
        return SmsManager.getDefault();
    }

    public static String describeActiveSims(Context context) {
        List<SubscriptionInfo> list = getActiveSubscriptions(context);
        if (list.isEmpty()) {
            if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                    != PackageManager.PERMISSION_GRANTED) {
                return "Grant Phone State permission in Permissions tab to view SIM names.";
            }
            return "No active SIM metadata available (using system default).";
        }
        StringBuilder sb = new StringBuilder();
        for (SubscriptionInfo info : list) {
            if (sb.length() > 0) {
                sb.append("  •  ");
            }
            int slot = info.getSimSlotIndex() + 1;
            CharSequence name = info.getDisplayName();
            if (TextUtils.isEmpty(name)) {
                name = info.getCarrierName();
            }
            sb.append("SIM ").append(slot);
            if (!TextUtils.isEmpty(name)) {
                sb.append(": ").append(name);
            }
        }
        return sb.toString();
    }

    private static int findSubscriptionIdForSlot(Context context, int targetSlotIndex) {
        List<SubscriptionInfo> list = getActiveSubscriptions(context);
        for (SubscriptionInfo info : list) {
            if (info.getSimSlotIndex() == targetSlotIndex) {
                return info.getSubscriptionId();
            }
        }
        return SubscriptionManager.INVALID_SUBSCRIPTION_ID;
    }

    private static String findCarrierLabel(Context context, int subId, int slotIndex) {
        List<SubscriptionInfo> list = getActiveSubscriptions(context);
        for (SubscriptionInfo info : list) {
            boolean matchesSub = subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
                    && info.getSubscriptionId() == subId;
            boolean matchesSlot = slotIndex >= 0 && info.getSimSlotIndex() == slotIndex;
            if (matchesSub || matchesSlot) {
                CharSequence name = info.getDisplayName();
                if (TextUtils.isEmpty(name)) {
                    name = info.getCarrierName();
                }
                return name == null ? "" : name.toString().trim();
            }
        }
        return "";
    }

    private static List<SubscriptionInfo> getActiveSubscriptions(Context context) {
        if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) {
            return Collections.emptyList();
        }
        try {
            SubscriptionManager manager =
                    (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
            if (manager == null) {
                return Collections.emptyList();
            }
            List<SubscriptionInfo> list = manager.getActiveSubscriptionInfoList();
            return list == null ? Collections.<SubscriptionInfo>emptyList() : list;
        } catch (SecurityException e) {
            return Collections.emptyList();
        }
    }
}
