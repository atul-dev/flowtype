package app.flowtype.testfield;

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;

/**
 * A text field in another app. It reports its contents to the log, so that the test can check
 * what arrived without depending on the accessibility tree it is testing.
 */
public class FieldActivity extends Activity {
    private static final String TAG = "FlowTypeField";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EditText field = new EditText(this);
        field.setHint("Message");
        configure(field);
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                Log.i(TAG, "text=" + s);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        setContentView(field);
        field.requestFocus();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            Log.i(TAG, "ready");
        }
    }

    protected void configure(EditText field) {
    }
}
