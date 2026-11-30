package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Globe en points : continents verts fixes, rotation lente. */
public class WelcomeGlobeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = Color.rgb(140, 120, 255);
    private boolean lightBg, animating = true;
    private long start = SystemClock.uptimeMillis();
    private final float[][] buf = new float[3][];
    private final int[] cnt = new int[3];

    public WelcomeGlobeView(Context c) { super(c); init(); }
    public WelcomeGlobeView(Context c, AttributeSet a) { super(c, a); init(); }
    public WelcomeGlobeView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        ensurePoints();
        for (int i = 0; i < 3; i++) buf[i] = new float[PTS * 2];
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setPalette(int bg, int acc) {
        accent = Color.rgb(Color.red(acc), Color.green(acc), Color.blue(acc));
        lightBg = (0.299f * Color.red(bg) + 0.587f * Color.green(bg) + 0.114f * Color.blue(bg)) > 150f;
        invalidate();
    }

    public void setMinimal(boolean minimal) { invalidate(); }

    public void showAnimated() {
        animate().cancel();
        setVisibility(VISIBLE);
        animating = true;
        start = SystemClock.uptimeMillis();
        animate().alpha(1f).setDuration(260).start();
        postInvalidateOnAnimation();
    }

    public void hideAnimated() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        animate().alpha(0f).setDuration(280).withEndAction(() -> {
            if (getAlpha() < 0.05f) { animating = false; setVisibility(GONE); }
        }).start();
    }

    private static int a(int c, int al) { return Color.argb(Math.max(0, Math.min(255, al)), Color.red(c), Color.green(c), Color.blue(c)); }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f, cy = h / 2f, d = getResources().getDisplayMetrics().density, r = Math.min(w, h) * 0.46f;
        float t = (SystemClock.uptimeMillis() - start) / 1000f, k = lightBg ? 1.25f : 1f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(d);
        paint.setColor(a(accent, (int) (70 * k)));
        canvas.drawCircle(cx, cy, r, paint);
        double c0 = 0.6 + t * 0.16, tilt = 0.4;
        double cC = Math.cos(c0), sC = Math.sin(c0), cT = Math.cos(tilt), sT = Math.sin(tilt);
        cnt[0] = cnt[1] = cnt[2] = 0;
        for (int i = 0; i < PTS; i++) {
            double xc = SIN_LON[i] * cC - COS_LON[i] * sC;
            double zc = COS_LAT[i] * (COS_LON[i] * cC + SIN_LON[i] * sC);
            double z = sT * SIN_LAT[i] + cT * zc;
            if (z <= 0.04) continue;
            double y = cT * SIN_LAT[i] - sT * zc;
            int b = z > 0.55 ? 2 : (z > 0.25 ? 1 : 0);
            buf[b][cnt[b]++] = cx + (float) (COS_LAT[i] * xc * r);
            buf[b][cnt[b]++] = cy - (float) (y * r);
        }
        int green = lightBg ? Color.rgb(34, 150, 84) : Color.rgb(70, 210, 130);
        int[] al = {45, 95, 165};
        float[] sz = {1.4f, 1.9f, 2.3f};
        for (int b = 0; b < 3; b++) {
            paint.setStrokeWidth(d * sz[b]);
            paint.setColor(a(green, (int) (al[b] * k)));
            canvas.drawPoints(buf[b], 0, cnt[b], paint);
        }
        if (animating) postInvalidateOnAnimation();
    }

    // Continents simplifiés (longitude, latitude), tracés en projection orthographique.
    private static final double[][][] LAND = {
        // Amérique du Nord
        {{-165,68},{-140,70},{-115,70},{-95,72},{-80,69},{-65,62},{-56,52},{-66,44},{-75,38},{-81,31},{-80,25},{-84,30},{-90,29},{-97,27},{-97,21},{-90,21},{-87,16},{-83,10},{-78,8},{-80,7},{-85,10},{-92,15},{-105,20},{-112,28},{-117,32},{-124,40},{-124,48},{-135,58},{-150,60},{-165,60},{-166,64}},
        // Groenland
        {{-55,60},{-45,60},{-20,70},{-20,80},{-45,83},{-65,80},{-70,76},{-55,68}},
        // Amérique du Sud
        {{-78,8},{-72,12},{-62,10},{-52,5},{-50,0},{-35,-6},{-39,-14},{-41,-22},{-48,-26},{-58,-35},{-65,-42},{-68,-52},{-72,-54},{-75,-48},{-73,-38},{-71,-28},{-70,-18},{-76,-14},{-81,-5},{-80,0},{-77,4}},
        // Eurasie
        {{-9,37},{-9,43},{-2,44},{-5,48},{2,51},{8,54},{10,58},{5,62},{15,69},{30,71},{60,69},{80,73},{105,78},{130,72},{160,70},{180,68},{170,62},{160,58},{156,51},{142,52},{140,45},{130,42},{127,35},{122,40},{121,31},{118,24},{108,21},{106,10},{100,13},{103,2},{98,8},{97,17},{90,22},{80,15},{77,8},{73,20},{67,25},{57,26},{59,22},{52,16},{43,12},{35,28},{35,31},{36,36},{27,37},{24,40},{22,37},{19,42},{12,44},{8,44},{3,43},{-1,37},{-5,36}},
        // Afrique
        {{-17,21},{-13,28},{-6,35},{10,37},{11,33},{20,31},{32,31},{35,28},{43,12},{51,12},{40,-3},{40,-15},{35,-24},{32,-29},{20,-35},{18,-33},{12,-17},{14,-8},{9,-1},{9,4},{-8,4},{-13,8},{-17,14}},
        // Australie
        {{114,-22},{122,-18},{130,-12},{137,-12},{142,-11},{146,-19},{153,-26},{150,-37},{141,-38},{131,-31},{115,-34}},
        // Îles : Royaume-Uni, Japon, Madagascar, Sumatra
        {{-5,50},{1,51},{0,54},{-3,58},{-6,56}},
        {{130,31},{135,34},{141,38},{142,44},{140,41},{136,36},{131,34}},
        {{44,-25},{47,-25},{50,-15},{49,-12},{44,-17}},
        {{95,5},{104,-3},{106,-6},{100,-1}},
    };

    private static boolean inside(double lon, double lat, double[][] poly) {
        boolean in = false;
        for (int i = 0, j = poly.length - 1; i < poly.length; j = i++) {
            double xi = poly[i][0], yi = poly[i][1], xj = poly[j][0], yj = poly[j][1];
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) in = !in;
        }
        return in;
    }

    private static int PTS;
    private static double[] SIN_LAT, COS_LAT, SIN_LON, COS_LON;

    /** Grille régulière (pas ~3,4°) filtrée par les continents : calculée une seule fois. */
    private static synchronized void ensurePoints() {
        if (SIN_LAT != null) return;
        double step = 3.4;
        double[] la = new double[4000], lo = new double[4000];
        int n = 0;
        for (double lat = -80; lat <= 80; lat += step) {
            double ls = step / Math.max(0.2, Math.cos(Math.toRadians(lat)));
            for (double lon = -180; lon < 180 && n < 4000; lon += ls) {
                for (double[][] poly : LAND) {
                    if (inside(lon, lat, poly)) { la[n] = lat; lo[n] = lon; n++; break; }
                }
            }
        }
        SIN_LAT = new double[n]; COS_LAT = new double[n]; SIN_LON = new double[n]; COS_LON = new double[n];
        for (int i = 0; i < n; i++) {
            SIN_LAT[i] = Math.sin(Math.toRadians(la[i])); COS_LAT[i] = Math.cos(Math.toRadians(la[i]));
            SIN_LON[i] = Math.sin(Math.toRadians(lo[i])); COS_LON[i] = Math.cos(Math.toRadians(lo[i]));
        }
        PTS = n;
    }
    private static boolean inside(double lon, double lat, double[][] p) {
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++)
            if ((p[i][1] > lat) != (p[j][1] > lat) && lon < (p[j][0] - p[i][0]) * (lat - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
        return in;
    }

    private static int PTS;
    private static double[] SIN_LAT, COS_LAT, SIN_LON, COS_LON;

    private static synchronized void ensurePoints() {
        if (SIN_LAT != null) return;
        double[] la = new double[4000], lo = new double[4000];
        int n = 0;
        for (double lat = -80; lat <= 80; lat += 3.4) {
            double ls = 3.4 / Math.max(0.2, Math.cos(Math.toRadians(lat)));
            for (double lon = -180; lon < 180 && n < 4000; lon += ls)
                for (double[][] poly : LAND) if (inside(lon, lat, poly)) { la[n] = lat; lo[n++] = lon; break; }
        }
        SIN_LAT = new double[n]; COS_LAT = new double[n]; SIN_LON = new double[n]; COS_LON = new double[n];
        for (int i = 0; i < n; i++) {
            SIN_LAT[i] = Math.sin(Math.toRadians(la[i])); COS_LAT[i] = Math.cos(Math.toRadians(la[i]));
            SIN_LON[i] = Math.sin(Math.toRadians(lo[i])); COS_LON[i] = Math.cos(Math.toRadians(lo[i]));
        }
        PTS = n;
    }
}
