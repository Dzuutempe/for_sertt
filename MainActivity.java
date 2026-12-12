package com.lighttools.buram;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 96, 48, 48);
        add(box, "Aktifkan Aksesibilitas", () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        add(box, "Tampilkan menu", () -> {
            if (MenuService.self == null) Toast.makeText(this, "Aksesibilitas belum aktif", Toast.LENGTH_SHORT).show();
            else MenuService.self.openMenu();
        });
        TextView t = new TextView(this);
        t.setText("\nPosisi menu");
        box.addView(t);
        String[] names = {"Atas", "Bawah", "Kiri", "Kanan"};
        RadioGroup g = new RadioGroup(this);
        for (int i = 0; i < 4; i++) {
            RadioButton r = new RadioButton(this);
            r.setText(names[i]);
            r.setId(100 + i);
            g.addView(r);
        }
        g.check(100 + getSharedPreferences("c", 0).getInt("pos", 3));
        g.setOnCheckedChangeListener((x, id) -> getSharedPreferences("c", 0).edit().putInt("pos", id - 100).apply());
        box.addView(g);
        setContentView(box);
    }
    private void add(LinearLayout box, String text, Runnable run) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setOnClickListener(v -> run.run());
        box.addView(btn);
    }
}
