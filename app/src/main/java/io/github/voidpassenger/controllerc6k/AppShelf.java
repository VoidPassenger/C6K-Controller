package io.github.voidpassenger.controllerc6k;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class AppShelf {
    private final MainActivity app;
    private final SharedPreferences prefs;
    private final MagiConnect wifi;
    private final List<Remote.App> cards;
    private List<Remote.App> installed;
    private int selected;
    private String picking;

    AppShelf(MainActivity activity, Bundle state) {
        app = activity;
        prefs = Remote.prefs(app);
        wifi = MagiConnect.get(app);
        cards = AppLibrary.cards(prefs);
        installed = AppLibrary.catalog(prefs);
        if (state != null) picking = state.getString("picking_logo");
    }

    void saveState(Bundle out) { out.putString("picking_logo", picking); }

    boolean back(String page) {
        switch (page) {
            case "app_edit", "app_wifi" -> show(false);
            case "app_details", "app_restore" -> show(true);
            case "app_catalog", "app_manual" -> {
                if (selected < 0) show(true); else details(selected);
            }
            case "app_crop" -> details(selected);
            default -> { return false; }
        }
        return true;
    }

    private int dp(float n) { return app.dp(n); }
    private String ip() {
        return app.usingWifi() && wifi.device() != null ? wifi.device().ip() : "";
    }

    private void store() {
        AppLibrary.save(prefs, cards);
        show(true);
    }

    void show(boolean edit) {
        installed = AppLibrary.catalog(prefs);
        LinearLayout body = app.openSheet(null, edit ? "app_edit" : "apps");
        Palette p = app.palette();
        LinearLayout head = app.row();
        TextView title = app.label(app.getString(edit ? R.string.edit_shortcuts : R.string.apps_title), 21, p.text(), true);
        title.setAccessibilityHeading(true);
        title.setPaddingRelative(dp(2), 0, dp(10), 0);
        body.setAccessibilityPaneTitle(title.getText());
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        View action = app.symbol(edit ? "check" : "pencil", p.highlight(), 21);
        action.setBackground(app.shape(p.highlightSurface(), 22, 0));
        app.click(action, edit ? app.getString(R.string.finish_edit) : app.getString(R.string.edit_apps), () -> show(!edit));
        head.addView(action, new LinearLayout.LayoutParams(dp(44), dp(44)));
        body.addView(head);
        app.spacer(body, 12);
        if (edit) {
            app.link(body, app.getString(R.string.add_app), () -> catalog(-1));
            app.spacer(body, 14);
        }
        List<ImageView> covers = new ArrayList<>();
        LinearLayout row = null;
        for (int i=0; i<cards.size(); i++) {
            if (i%3 == 0) {
                row=app.row();
                body.addView(row);
                app.spacer(body, 8);
            }
            app.addCell(row, tile(i, edit, covers), -2, i%3 != 2);
        }
        for (int i=cards.size(); i%3!=0; i++) app.addCell(row, new View(app), -2, i%3!=2);
        if (edit) {
            TextView restore = app.label(app.getString(R.string.restore_six), 14, p.muted(), true);
            restore.setGravity(Gravity.CENTER);
            body.addView(restore, new LinearLayout.LayoutParams(-1,dp(48)));
            app.click(restore, app.getString(R.string.restore_six), this::restore);
        }
        if (!ip().isEmpty()) wifi.apps((apps,error) -> {
            if (!app.sheetBodyVisible(body) || error != null) return;
            installed = apps;
            for (int i = 0; i < covers.size(); i++) {
                Remote.App current = AppLibrary.resolve(cards.get(i), installed);
                ImageView cover = covers.get(i);
                if (!current.equals(cover.getTag())) AppArtwork.show(cover, current, ip());
            }
        });
    }

    private View tile(int index, boolean edit, List<ImageView> covers) {
        Remote.App card = AppLibrary.resolve(cards.get(index), installed);
        LinearLayout tile = app.column();
        FrameLayout art = new FrameLayout(app);
        ImageView image = new ImageView(app);
        covers.add(image);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackground(app.shape(AppArtwork.background(card.logo()), 16, 0));
        image.setForeground(new RippleDrawable(ColorStateList.valueOf(0x33000000),
            app.shape(Color.TRANSPARENT, 16, 0x38ffffff), app.shape(Color.WHITE, 16, 0)));
        image.setClipToOutline(true);
        image.setDuplicateParentStateEnabled(true);
        art.setDuplicateParentStateEnabled(true);
        AppArtwork.show(image, card, ip());
        art.addView(image, new FrameLayout.LayoutParams(-1,-1));
        if (edit) {
            View badge = app.symbol("pencil", Color.WHITE, 14);
            badge.setBackground(app.shape(0xe61b1c22, 14, 0x44ffffff));
            FrameLayout.LayoutParams pos = new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.END|Gravity.TOP);
            pos.setMarginEnd(dp(4)); pos.topMargin=dp(4);
            art.addView(badge, pos);
        }
        int width = (dp(app.maxWidth()) - dp(18)*2 - dp(8)*2) / 3;
        tile.addView(art, new LinearLayout.LayoutParams(-1, Math.round(width * 9f / 16)));
        if (edit || prefs.getBoolean("button_labels",false)) {
            TextView name=app.label(card.name(),12,app.palette().text(),true);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(name,new LinearLayout.LayoutParams(-1,dp(32)));
        }
        app.click(tile, app.getString(edit ? R.string.edit_named : R.string.open_named, card.name()), () -> {
            if (edit) details(index);
            else app.launchApp(AppLibrary.resolve(cards.get(index), installed));
        });
        tile.setOnLongClickListener(v -> { details(index); return true; });
        return tile;
    }

    private void restore() {
        LinearLayout body = app.openSheet(app.getString(R.string.restore_question), "app_restore");
        app.paragraph(body, app.getString(R.string.restore_hint));
        app.link(body, app.getString(R.string.restore_shortcuts), () -> {
            cards.clear();
            Collections.addAll(cards, Remote.APPS);
            store();
        });
        app.link(body, app.getString(R.string.cancel), () -> show(true));
    }

    private void details(int index) {
        selected=index;
        Remote.App card=cards.get(index);
        Remote.App actual=AppLibrary.resolve(card,installed);
        LinearLayout body=app.openSheet(card.name(),"app_details");
        ImageView preview=new ImageView(app);
        preview.setBackground(app.shape(AppArtwork.background(actual.logo()), 16, 0));
        preview.setClipToOutline(true);
        AppArtwork.show(preview,actual,ip());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(160),dp(90));
        size.gravity=Gravity.CENTER_HORIZONTAL;
        body.addView(preview,size);
        TextView support=app.paragraph(body, actual.key()==null ? app.getString(R.string.wifi_only) : app.getString(R.string.ir_wifi));
        support.setGravity(Gravity.CENTER);
        if (TvProtocol.link(actual) != null) {
            app.item(body, app.getString(R.string.sync_launch), null, "tv", false, () -> app.openAppLink(actual));
        }
        app.item(body,app.getString(R.string.package_name),actual.id(),"pencil",false,() -> manual(index));
        app.item(body,app.getString(R.string.switch_app),app.getString(R.string.switch_hint),"apps",false,() -> catalog(index));
        app.item(body,app.getString(R.string.choose_image),app.getString(R.string.crop_ratio),"device",false,() -> pick(card));
        app.item(body,app.getString(R.string.restore_image),null,"back",false,() -> {
            AppArtwork.reset(app,actual.logo());
            details(index);
        });
        LinearLayout order=app.row();
        body.addView(order);
        if (index>0) move(order,index,-1);
        if (index+1<cards.size()) move(order,index,1);
        if (cards.size()>1) {
            TextView remove=app.link(body,app.getString(R.string.remove_shortcut),() -> { cards.remove(index); store(); });
            remove.setTextColor(app.palette().highlight());
            remove.setBackground(app.shape(app.palette().highlightSurface(),24,0));
        }
        app.link(body, app.getString(R.string.back_edit), () -> show(true));
    }

    private void move(LinearLayout row,int index,int direction) {
        String title=direction<0 ? app.getString(R.string.previous) : app.getString(R.string.next);
        TextView move=app.pill(title,app.palette().panel(),app.palette().text(),14);
        app.addCell(row,move,44,direction<0 && index+1<cards.size());
        app.click(move,title,() -> { Collections.swap(cards,index,index+direction); store(); });
    }

    private void catalog(int index) {
        selected=index;
        LinearLayout body=app.openSheet(index<0 ? app.getString(R.string.add_app) : app.getString(R.string.switch_app),"app_catalog");
        app.item(body,app.getString(R.string.manual_app),app.getString(R.string.enter_package),"keyboard",false,() -> manual(index));
        TextView status=app.paragraph(body, app.getString(R.string.finding_apps));
        LinearLayout list=app.column();
        body.addView(list);
        if (!installed.isEmpty()) results(list,index);
        if (ip().isEmpty()) {
            status.setText(installed.isEmpty() ? app.getString(R.string.apps_wifi) :
                app.getString(R.string.last_apps));
            app.link(body, app.getString(R.string.use_wifi), app::switchToWifi);
            return;
        }
        wifi.apps((apps,error) -> {
            if (!app.sheetBodyVisible(body)) return;
            if (error!=null) {
                status.setText(installed.isEmpty() ? error : app.getString(R.string.show_last, error));
                app.link(body,app.getString(R.string.retry),() -> catalog(index));
                return;
            }
            installed=apps;
            status.setText(apps.isEmpty() ? app.getString(R.string.no_apps) : app.getString(R.string.installed_apps));
            results(list,index);
        });
    }

    private void results(LinearLayout list,int index) {
        list.removeAllViews();
        for (Remote.App option : installed) {
            boolean present=contains(option,index);
            app.item(list,option.name(),present ? app.getString(R.string.already_added, option.id()) : option.id(),
                "apps",present,() -> put(index,option));
        }
    }

    private boolean contains(Remote.App option,int ignore) {
        for (int i=0;i<cards.size();i++)
            if (i!=ignore && AppLibrary.same(AppLibrary.resolve(cards.get(i),installed),option)) return true;
        return false;
    }

    private void manual(int index) {
        selected=index;
        LinearLayout body=app.openSheet(index<0 ? app.getString(R.string.manual_app) : app.getString(R.string.package_name),"app_manual");
        EditText name=app.field(app.getString(R.string.app_name_hint),InputType.TYPE_CLASS_TEXT);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        EditText id=app.field(app.getString(R.string.example_package), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        id.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        if (index>=0) {
            Remote.App current=AppLibrary.resolve(cards.get(index),installed);
            name.setText(current.name());
            id.setText(current.id());
        }
        app.paragraph(body,app.getString(R.string.name_on_remote));
        body.addView(name,new LinearLayout.LayoutParams(-1,dp(52)));
        app.spacer(body,14);
        app.paragraph(body,app.getString(R.string.package_on_tv));
        body.addView(id,new LinearLayout.LayoutParams(-1,dp(52)));
        app.paragraph(body,app.getString(R.string.ir_key_needed));
        app.link(body,app.getString(R.string.save_app),() -> {
            String title=name.getText().toString().trim(), pkg=id.getText().toString().trim();
            if (title.isEmpty()) { name.setError(app.getString(R.string.enter_name)); return; }
            if (!AppLibrary.valid(pkg)) { id.setError(app.getString(R.string.package_format)); return; }
            app.hideKeyboard(id);
            put(index,AppLibrary.resolve(AppLibrary.identify(pkg,title,""),installed));
        });
    }

    private void put(int index,Remote.App appInfo) {
        if (contains(appInfo,index)) { app.toast(app.getString(R.string.app_duplicate)); return; }
        if (index<0) cards.add(appInfo); else cards.set(index,appInfo);
        store();
        if (appInfo.key()==null) app.toast(app.getString(R.string.app_over_wifi));
    }

    private void pick(Remote.App card) {
        picking=card.id();
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try { app.startActivityForResult(intent, MainActivity.CHOOSE_LOGO); }
        catch (android.content.ActivityNotFoundException e) { app.toast(app.getString(R.string.no_picker)); }
    }

    void crop(Uri uri) {
        for (int i=0;i<cards.size();i++) {
            if (!cards.get(i).id().equals(picking)) continue;
            Remote.App card=AppLibrary.resolve(cards.get(i),installed);
            selected=i;
            LinearLayout body=app.openSheet(app.getString(R.string.adjust_image),"app_crop");
            app.paragraph(body,app.getString(R.string.loading_image));
            AppArtwork.choose(app,uri,source -> {
                if (!app.sheetBodyVisible(body)) return;
                if (source==null) { app.toast(app.getString(R.string.image_error)); details(selected); return; }
                body.removeAllViews();
                new ArtworkCrop(app,body,source,card.logo(),output -> {
                    AppArtwork.save(app,card.logo(),output,saved -> {
                        if (!app.sheetBodyVisible(body)) return;
                        if (saved) show(true); else app.toast(app.getString(R.string.save_error));
                    });
                });
            });
            break;
        }
    }
}
