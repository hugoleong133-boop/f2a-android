package local.f2a.totp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import java.util.List;

public class AddAccountActivity extends Activity {
    private static final int REQ_SCAN = 2001;

    private EditText issuerInput;
    private EditText nameInput;
    private EditText secretInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add);

        issuerInput = findViewById(R.id.issuerInput);
        nameInput = findViewById(R.id.nameInput);
        secretInput = findViewById(R.id.secretInput);

        ((Button) findViewById(R.id.scanButton)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivityForResult(new Intent(AddAccountActivity.this, ScanActivity.class), REQ_SCAN);
            }
        });
        ((Button) findViewById(R.id.saveButton)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });
        ((Button) findViewById(R.id.cancelButton)).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SCAN && resultCode == RESULT_OK && data != null) {
            String text = data.getStringExtra("result");
            Account a = OtpAuthUri.parse(text);
            if (a != null) {
                issuerInput.setText(a.issuer);
                nameInput.setText(a.name);
                secretInput.setText(a.secret);
            } else {
                Toast.makeText(this, "二维码不是 otpauth:// 格式", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void save() {
        String secret = secretInput.getText().toString().replace(" ", "").toUpperCase();
        if (TOTP.base32Decode(secret) == null) {
            Toast.makeText(this, "密钥不是合法 Base32", Toast.LENGTH_SHORT).show();
            return;
        }
        Account a = new Account();
        a.id = java.util.UUID.randomUUID().toString();
        a.issuer = issuerInput.getText().toString().trim();
        a.name = nameInput.getText().toString().trim();
        if (a.name.isEmpty()) a.name = "未命名";
        a.secret = secret;
        a.algorithm = "SHA1";
        a.digits = 6;
        a.period = 30;

        Vault v = new Vault(this);
        List<Account> list = v.load();
        list.add(a);
        v.save(list);
        finish();
    }
}
