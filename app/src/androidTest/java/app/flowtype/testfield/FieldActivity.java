package app.flowtype.testfield;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;

public class FieldActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EditText field = new EditText(this);
        field.setHint("Message");
        configure(field);
        setContentView(field);
        field.requestFocus();
    }

    protected void configure(EditText field) {
    }
}
