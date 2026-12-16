package org.popcap.bridge;

import android.app.NativeActivity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.PointerIcon;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;

/**
 * Give a native game a genuine Android InputConnection. The game draws the
 * field and caret; a one-pixel editor outside the playfield receives the IME.
 * Many keyboards commit composing text and never emit any AKEYCODE_* events.
 */
public final class GameActivity extends NativeActivity {
    static { System.loadLibrary("game"); PurbleGraphics.bind(); }
    private static native void postKey(int virtualKey, int character);
    private View nativeView;
    private GameEditor editor;
    private boolean active;
    private boolean wantKeyboard;
    private String mirror = "";
    private final Runnable showKeyboard = new Runnable() {
        @Override public void run() {
            if (!active || !wantKeyboard || editor == null || !editor.hasWindowFocus()) return;
            editor.requestFocus();
            InputMethodManager imm = (InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(editor, 0);
        }
    };

    // Hide Android's hardware pointer on this activity and its dialogs, not
    // the IME, the game's own focus/selection graphics, or system windows.
    static void hidePointer(View view) {
        if (view == null) return;
        final PointerIcon hidden = PointerIcon.getSystemIcon(view.getContext(), PointerIcon.TYPE_NULL);
        hidePointer(view, hidden);
    }
    private static void hidePointer(View view, PointerIcon hidden) {
        view.setPointerIcon(hidden);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) hidePointer(group.getChildAt(i), hidden);
        }
    }
    @Override protected void onCreate(Bundle state) {
        PurblePolicy.attach(this);
        PurbleDialogs.attach(this);
        super.onCreate(state);
        nativeView = getWindow().getDecorView().findFocus();
        if (nativeView == null) nativeView = findViewById(android.R.id.content);
        editor = new GameEditor(this);
        editor.setVisibility(View.GONE);
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setTextColor(Color.TRANSPARENT);
        editor.setCursorVisible(false);
        editor.setAlpha(0f);
        editor.setSingleLine(true);
        editor.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_FULLSCREEN
                | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        editor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        editor.setSaveEnabled(false);
        editor.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(android.widget.TextView view, int id, KeyEvent event) {
                if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) done();
                return true;
            }
        });
        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int n, int after) {}
            @Override public void onTextChanged(CharSequence s, int a, int before, int n) {}
            @Override public void afterTextChanged(Editable content) {
                if (!active) return;
                StringBuilder ascii = new StringBuilder();
                for (int i = 0; i < content.length(); ++i) {
                    char c = content.charAt(i);
                    if (c >= 32 && c <= 126) ascii.append(c);
                }
                String next = ascii.toString();
                // Replay only the changed suffix. Handles replacing composing
                // spans and paste without typing the old prefix twice.
                int common = 0;
                while (common < mirror.length() && common < next.length()
                        && mirror.charAt(common) == next.charAt(common)) ++common;
                for (int i = mirror.length(); i > common; --i) postKey(8, 8);
                for (int i = common; i < next.length(); ++i) {
                    char c = next.charAt(i);
                    int vk = c >= 'a' && c <= 'z' ? c - 32 : c;
                    if (c == '.') vk=0xbe;
                    if (c == ',') vk=0xbc;
                    if (c == '-' || c == '_') vk=0xbd;
                    if (c == '\'') vk=0xde;
                    postKey(vk, c);
                }
                mirror = next;
            }
        });
        addContentView(editor, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.END));
        hidePointer(getWindow().getDecorView());
    }

    // Called via JNI on the UI looper by the native text-widget watcher.
    @Override protected void onDestroy() {
        PurbleDialogs.detach(this);
        super.onDestroy();
    }
    public void setGameKeyboard(boolean show) {
        if (editor == null || isFinishing() || isDestroyed()) return;
        editor.removeCallbacks(showKeyboard);
        wantKeyboard = show;
        InputMethodManager imm = (InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if (show) {
            if (!active) {
                mirror = "";
                editor.setText("");
                editor.setVisibility(View.VISIBLE);
                editor.requestFocus();
                active = true;
                if (imm != null) imm.restartInput(editor);
            }
            editor.post(showKeyboard);
        } else {
            active = false;
            if (imm != null) imm.hideSoftInputFromWindow(editor.getWindowToken(), 0);
            editor.clearFocus();
            editor.setVisibility(View.GONE);
            if (nativeView != null) nativeView.requestFocus();
        }
    }

    private void done() {
        if (!active) return;
        postKey(13, 13);
        setGameKeyboard(false);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) hidePointer(getWindow().getDecorView());
        if (focused && editor != null && active && wantKeyboard) editor.post(showKeyboard);
    }

    private final class GameEditor extends EditText {
        @Override public PointerIcon onResolvePointerIcon(android.view.MotionEvent event, int pointerIndex) {
            return PointerIcon.getSystemIcon(getContext(), PointerIcon.TYPE_NULL);
        }
        GameEditor(Context context) { super(context); }
        @Override public InputConnection onCreateInputConnection(EditorInfo info) {
            InputConnection base = super.onCreateInputConnection(info);
            if (base == null) return null;
            return new InputConnectionWrapper(base, false) {
                @Override public boolean deleteSurroundingText(int before, int after) {
                    if (active && before > 0 && length() == 0) {
                        // The original field may already contain a saved name.
                        postKey(8, 8);
                        return true;
                    }
                    return super.deleteSurroundingText(before, after);
                }
                @Override public boolean deleteSurroundingTextInCodePoints(int before, int after) {
                    if (active && before > 0 && length() == 0) {
                        postKey(8, 8);
                        return true;
                    }
                    return super.deleteSurroundingTextInCodePoints(before, after);
                }
            };
        }
        @Override public boolean onKeyDown(int key, KeyEvent event) {
            if (active && key == KeyEvent.KEYCODE_DEL && length() == 0) {
                postKey(8,8);
                return true;
            }
            if (active && (key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                done();
                return true;
            }
            return super.onKeyDown(key, event);
        }
    }
}
