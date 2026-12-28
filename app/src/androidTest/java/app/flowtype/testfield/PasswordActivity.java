package app.flowtype.testfield;

import android.text.InputType;
import android.widget.EditText;

public class PasswordActivity extends FieldActivity {
    @Override
    protected void configure(EditText field) {
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    }
}
