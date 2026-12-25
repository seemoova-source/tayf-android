package com.seemoova.tayf;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.util.Calendar;

/** Turns a parsed intent into a real device action and returns what طيف should say. */
public final class Actions {

    public static final class Result {
        public final String say; public final boolean spokeText;
        Result(String s, boolean t){ say = s; spokeText = t; }
    }

    private Actions(){}

    private static boolean has(Context c, String p){
        return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    public static String toLatinDigits(String s){ return Arabic.toLatinDigits(s); }
    public static int[] parseTime(String raw){ return Arabic.parseTime(raw); }

    public static Result run(Context c, Arabic.Intent in){
        try {
            switch (in.kind){
                case OPEN_APP: {
                    Apps.Entry e = Apps.find(c, in.target);
                    if (e == null) return new Result("مش لاقي تطبيق اسمه " + in.target, false);
                    if (Apps.launch(c, e)) return new Result("بفتح " + e.label, false);
                    return new Result("حاولت أفتح " + e.label + " ومعرفتش", false);
                }
                case CALL: {
                    String num = Contacts.findNumber(c, in.target);
                    if (num == null) return new Result("مفيش رقم باسم " + in.target + " في جهات الاتصال", false);
                    Intent i = new Intent(has(c, Manifest.permission.CALL_PHONE) ? Intent.ACTION_CALL : Intent.ACTION_DIAL);
                    i.setData(Uri.parse("tel:" + Uri.encode(num)));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("بتصل بـ " + in.target, false);
                }
                case SMS: {
                    String num = Contacts.findNumber(c, in.target);
                    if (num == null) return new Result("مفيش رقم باسم " + in.target, false);
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + num));
                    if (in.extra != null) i.putExtra("sms_body", in.extra);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("فتحت رسالة لـ " + in.target + (in.extra == null ? "" : "، راجعها وابعت"), false);
                }
                case WHATSAPP: {
                    String num = Contacts.findNumber(c, in.target);
                    if (num == null) return new Result("مفيش رقم باسم " + in.target, false);
                    String digits = toLatinDigits(num).replaceAll("[^0-9]", "");
                    String url = "https://wa.me/" + digits + (in.extra == null ? "" : "?text=" + Uri.encode(in.extra));
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("فتحت واتساب لـ " + in.target + (in.extra == null ? "" : "، الرسالة مكتوبة، ابعت"), false);
                }
                case ALARM: {
                    int[] hm = parseTime(in.target);
                    if (hm == null) return new Result("مفهمتش الوقت، قول مثلاً: منبه ٧ الصبح", false);
                    Intent i = new Intent("android.intent.action.SET_ALARM");
                    i.putExtra("android.intent.extra.alarm.HOUR", hm[0]);
                    i.putExtra("android.intent.extra.alarm.MINUTES", hm[1]);
                    i.putExtra("android.intent.extra.alarm.MESSAGE", "منبه طيف");
                    i.putExtra("android.intent.extra.alarm.SKIP_UI", false);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("ظبطت منبه " + hm[0] + ":" + (hm[1] < 10 ? "0" + hm[1] : "" + hm[1]), false);
                }
                case WIFI: {
                    Intent i = new Intent(Settings.ACTION_WIFI_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("فتحت إعدادات الواي فاي", false);
                }
                case BLUETOOTH: {
                    Intent i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("فتحت إعدادات البلوتوث", false);
                }
                case TORCH: {
                    CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
                    String id = cm.getCameraIdList()[0];
                    cm.setTorchMode(id, true);
                    return new Result("شغلت الكشاف", false);
                }
                case SETTINGS: {
                    Intent i = new Intent(Settings.ACTION_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("فتحت الإعدادات", false);
                }
                case SEARCH_WEB: {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(in.target)));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("بدور على " + in.target, false);
                }
                case SEARCH_YT: {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(in.target)));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return new Result("بدور في يوتيوب على " + in.target, false);
                }
                case READ_TEXT:
                    return new Result(in.target, true);
                case TIME: {
                    Calendar cal = Calendar.getInstance();
                    String time = DateFormat.format("h:mm a", cal).toString();
                    String[] ar = {"الحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت"};
                    int dow = cal.get(Calendar.DAY_OF_WEEK) - 1;
                    return new Result("الساعة " + toLatinDigits(time) + "، " + ar[dow], false);
                }
                case STOP:
                    return new Result("", false);
                default:
                    return null;
            }
        } catch (Exception e){
            return new Result("حصلت مشكلة وأنا بنفذ الطلب: " + e.getClass().getSimpleName(), false);
        }
    }
}
