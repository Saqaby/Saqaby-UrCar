package sa.urcar.home;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** The home screen itself, smaller, driven by a play (Demo) and under a glass that ends every touch. */
final class Preview extends FrameLayout {
    final Demo demo;
    private final Panel panel;
    private final Drive drive;

    Preview(Context c, int w, int h) {
        super(c);
        Panel.Actions none = new Panel.Actions() {
            @Override public void youtube() { } @Override public void bluetooth() { } @Override public void settings() { } @Override public void apps() { } @Override public void hub() { } @Override public void radio() { }
            @Override public void khatma() { } @Override public void openMusic() { } @Override public void library() { } @Override public void clock() { } @Override public void prayer() { }
        };
        Runnable no = () -> { };
        demo = new Demo(c);
        panel = new Panel(c, none, h);
        drive = new Drive(c, h, no, no, no, no, no, no, no);
        addView(HomeActivity.halves(c, panel, drive, w, h, none, no, no), new LayoutParams(-1, -1));
        View glass = new View(c);
        glass.setClickable(true);
        addView(glass, new LayoutParams(-1, -1));
        panel.setDay(demo.s.light); drive.setDay(demo.s.light);
        panel.showLibrary(false);
        panel.showKhatma("ختمة السيارة", "٣٧٪، سورة الكهف", false);
        panel.showRadio("إذاعة القرآن", "FM ١٠٠", false);
    }
    /** The settings': a car on its way at a fixed hour, by day or by night. */
    Preview still(boolean day) {
        demo.play(day ? "80" : "night");
        demo.s.speed = 87; demo.s.limit = 100; demo.s.bearing = 40; demo.s.moving = true;
        demo.s.light = day;
        paint();
        return this;
    }
    void paint() { demo.s.paint(panel, drive); }
}
