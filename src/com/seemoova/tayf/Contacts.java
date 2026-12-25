package com.seemoova.tayf;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;

/** Resolves a spoken name to a phone number. */
public final class Contacts {

    private Contacts(){}

    public static String findNumber(Context c, String name){
        String want = Arabic.normalize(name);
        if (want.length() < 2) return null;
        Cursor cur = null;
        String exact = null, partial = null;
        try {
            cur = c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                                 ContactsContract.CommonDataKinds.Phone.NUMBER},
                    null, null, null);
            if (cur == null) return null;
            int n = 0;
            while (cur.moveToNext() && n < 4000){
                n++;
                String dn = cur.getString(0);
                String num = cur.getString(1);
                if (dn == null || num == null || num.trim().length() < 3) continue;
                String norm = Arabic.normalize(dn);
                if (norm.equals(want)){ if (exact == null) exact = num; }
                else if (exact == null && partial == null && (norm.startsWith(want) || norm.contains(want))) partial = num;
            }
        } catch (Exception ignored){ }
        finally { if (cur != null) try { cur.close(); } catch (Exception ignored){ } }
        return exact != null ? exact : partial;
    }
}
