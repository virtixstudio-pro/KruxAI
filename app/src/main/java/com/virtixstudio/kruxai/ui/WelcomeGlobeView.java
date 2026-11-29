package com.virtixstudio.kruxai.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Globe animé (fil de fer, continents verts) qui entoure le message d'accueil. Couleurs = thème courant. */
public class WelcomeGlobeView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private int accent = Color.rgb(140, 120, 255);
    private boolean lightBg = false;
    private boolean minimal = false;
    private boolean animating = true;
    private long start = SystemClock.uptimeMillis();

    public WelcomeGlobeView(Context c) { super(c); }
    public WelcomeGlobeView(Context c, AttributeSet a) { super(c, a); }
    public WelcomeGlobeView(Context c, AttributeSet a, int s) { super(c, a, s); }

    /** Suit les réglages actuels : fond et couleur d'accent du thème. */
    public void setPalette(int background, int accentColor) {
        accent = Color.rgb(Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        lightBg = (0.299f * Color.red(background) + 0.587f * Color.green(background)
                + 0.114f * Color.blue(background)) > 150f;
        invalidate();
    }

    /** Réglage « Minimal sombre » : pas de halo lumineux. */
    public void setMinimal(boolean minimal) {
        this.minimal = minimal;
        invalidate();
    }

    public void showAnimated() {
        animate().cancel();
        setVisibility(VISIBLE);
        animating = true;
        start = SystemClock.uptimeMillis();
        animate().alpha(1f).setDuration(260).start();
        postInvalidateOnAnimation();
    }

    /** Disparition douce à l'envoi du message. */
    public void hideAnimated() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        animate().alpha(0f).setDuration(280).withEndAction(() -> {
            if (getAlpha() < 0.05f) {
                animating = false;
                setVisibility(GONE);
            }
        }).start();
    }

    private int a(int c, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(c), Color.green(c), Color.blue(c));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) * 0.46f;
        float t = (SystemClock.uptimeMillis() - start) / 1000f;
        // Tracé adouci : le titre, le sous-titre et les suggestions passent par-dessus le globe.
        float k = (lightBg ? 1.35f : 1f) * 0.6f;

        // Plus de carte pleine derrière : seulement les continents et le fil de fer.
        drawStars(canvas, w, h, t);
        drawMoon(canvas, cx, cy, r, t, true);
        drawContinents(canvas, cx, cy, r, t);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(getResources().getDisplayMetrics().density * 1.2f);
        paint.setColor(a(accent, (int) (150 * k)));
        canvas.drawCircle(cx, cy, r, paint);

        // Parallèles (inclinés), fixes.
        float tilt = 0.28f;
        paint.setColor(a(accent, (int) (70 * k)));
        for (int i = -2; i <= 2; i++) {
            double lat = Math.toRadians(i * 28.0);
            float rx = (float) (r * Math.cos(lat));
            float ry = rx * tilt;
            float oy = (float) (r * Math.sin(lat)) * (1f - tilt * 0.4f);
            oval.set(cx - rx, cy + oy - ry, cx + rx, cy + oy + ry);
            canvas.drawOval(oval, paint);
        }

        // Méridiens qui tournent.
        for (int i = 0; i < 6; i++) {
            double phi = t * 0.45 + i * Math.PI / 6.0;
            float rx = (float) Math.abs(r * Math.sin(phi));
            paint.setColor(a(accent, (int) ((50 + 60 * Math.abs(Math.cos(phi))) * k)));
            oval.set(cx - rx, cy - r, cx + rx, cy + r);
            canvas.drawOval(oval, paint);
        }

        // Petit satellite en orbite.
        double ang = t * 0.9;
        float sx = cx + (float) (Math.cos(ang) * r * 1.12f);
        float sy = cy + (float) (Math.sin(ang) * r * 1.12f * 0.32f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(a(accent, 230));
        canvas.drawCircle(sx, sy, getResources().getDisplayMetrics().density * 3f, paint);

        drawMoon(canvas, cx, cy, r, t, false);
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

    private static final double[][] STARS = {
        {0.08,0.12},{0.22,0.05},{0.40,0.09},{0.62,0.04},{0.85,0.10},{0.93,0.28},{0.05,0.40},
        {0.95,0.52},{0.10,0.70},{0.30,0.88},{0.55,0.92},{0.80,0.85},{0.92,0.75},{0.15,0.55}};

    private void drawStars(Canvas canvas, float w, float h, float t) {
        float d = getResources().getDisplayMetrics().density;
        int col = lightBg ? accent : Color.WHITE;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < STARS.length; i++) {
            float tw = 0.5f + 0.5f * (float) Math.sin(t * 1.3 + i * 1.7);
            paint.setColor(a(col, (int) ((lightBg ? 30 : 40) + (lightBg ? 50 : 110) * tw)));
            canvas.drawCircle((float) STARS[i][0] * w, (float) STARS[i][1] * h, d * (1f + (i % 3) * 0.5f), paint);
        }
    }

    private void drawMoon(Canvas canvas, float cx, float cy, float r, float t, boolean behind) {
        double ang = t * 0.18 + 2.0;
        float depth = (float) Math.sin(ang);
        if ((depth < 0) != behind) return;
        float mr = r * 0.17f * (0.85f + 0.15f * depth);
        float ox = Math.min(r * 1.5f, getWidth() / 2f - mr * 1.3f);
        float mx = cx + (float) Math.cos(ang) * ox;
        float my = cy - r * 0.1f + depth * r * 0.3f;
        int base = lightBg ? Color.rgb(120, 120, 140) : Color.rgb(225, 225, 235);
        int al = behind ? 80 : 150;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(a(base, al));
        canvas.drawCircle(mx, my, mr, paint);
        paint.setColor(a(Color.rgb(140, 140, 160), al / 2));
        canvas.drawCircle(mx - mr * 0.30f, my - mr * 0.20f, mr * 0.22f, paint);
        canvas.drawCircle(mx + mr * 0.25f, my + mr * 0.30f, mr * 0.15f, paint);
        canvas.drawCircle(mx + mr * 0.35f, my - mr * 0.35f, mr * 0.10f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(getResources().getDisplayMetrics().density);
        paint.setColor(a(accent, al / 2));
        canvas.drawCircle(mx, my, mr * 1.12f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private final Path landPath = new Path();
    private final Path clipPath = new Path();

    private void drawContinents(Canvas canvas, float cx, float cy, float r, float t) {
        double centerLon = Math.toRadians(10.0) + t * 0.35;
        double tilt = 0.32;
        double cT = Math.cos(tilt), sT = Math.sin(tilt);
        clipPath.reset();
        clipPath.addCircle(cx, cy, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);
        landPath.reset();
        float[] pt = new float[2];
        for (double[][] poly : LAND) {
            for (int i = 0; i < poly.length; i++) {
                double[] p0 = poly[i], p1 = poly[(i + 1) % poly.length];
                int steps = 5;
                for (int s = 0; s < steps; s++) {
                    double f = s / (double) steps;
                    double lon = p0[0] + (p1[0] - p0[0]) * f;
                    double lat = p0[1] + (p1[1] - p0[1]) * f;
                    project(lon, lat, centerLon, cT, sT, pt);
                    float x = cx + pt[0] * r, y = cy - pt[1] * r;
                    if (i == 0 && s == 0) landPath.moveTo(x, y); else landPath.lineTo(x, y);
                }
            }
            landPath.close();
        }
        int green = lightBg ? Color.rgb(34, 150, 84) : Color.rgb(70, 210, 130);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(a(green, lightBg ? 120 : 105));
        canvas.drawPath(landPath, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(getResources().getDisplayMetrics().density * 1f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(a(green, 190));
        canvas.drawPath(landPath, paint);
        canvas.restore();
    }

    /** Projection orthographique ; la face cachée est ramenée sur le bord du disque. */
    private static void project(double lonDeg, double latDeg, double centerLon,
                                double cT, double sT, float[] out) {
        double lon = Math.toRadians(lonDeg) - centerLon, lat = Math.toRadians(latDeg);
        double x = Math.cos(lat) * Math.sin(lon);
        double y = cT * Math.sin(lat) - sT * Math.cos(lat) * Math.cos(lon);
        double z = sT * Math.sin(lat) + cT * Math.cos(lat) * Math.cos(lon);
        if (z < 0) {
            double n = Math.hypot(x, y);
            if (n > 1e-6) { x /= n; y /= n; }
        }
        out[0] = (float) x;
        out[1] = (float) y;
    }
}
