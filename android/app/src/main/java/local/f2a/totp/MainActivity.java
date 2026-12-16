package local.f2a.totp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_IMPORT = 1001;
    private static final int REQ_EXPORT = 1002;

    private Vault vault;
    private List<Account> accounts = new ArrayList<>();
    private AccountAdapter adapter;
    private ListView listView;
    private TextView emptyView;
    private String pendingPassword;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (adapter != null) adapter.notifyDataSetChanged();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        vault = new Vault(this);
        listView = findViewById(R.id.accountList);
        emptyView = findViewById(R.id.emptyView);
        adapter = new AccountAdapter();
        listView.setAdapter(adapter);

        findViewById(R.id.addButton).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AddAccountActivity.class));
            }
        });
        findViewById(R.id.menuButton).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showMenu(v);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        accounts = vault.load();
        adapter.notifyDataSetChanged();
        updateEmpty();
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    private void updateEmpty() {
        boolean empty = accounts.isEmpty();
        listView.setVisibility(empty ? View.GONE : View.VISIBLE);
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void showMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "导入备份…");
        pm.getMenu().add(0, 2, 0, "导出加密备份…");
        pm.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                if (item.getItemId() == 1) pickImport();
                else exportFlow();
                return true;
            }
        });
        pm.show();
    }

    private void pickImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_IMPORT);
    }

    private void exportFlow() {
        if (accounts.isEmpty()) { toast("没有账户"); return; }

        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        ll.setPadding(pad, dp(8), pad, 0);

        final EditText e1 = new EditText(this);
        e1.setHint("密码（至少 6 位）");
        e1.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final EditText e2 = new EditText(this);
        e2.setHint("再次输入密码");
        e2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ll.addView(e1);
        ll.addView(e2);

        new AlertDialog.Builder(this)
                .setTitle("导出加密备份")
                .setView(ll)
                .setNegativeButton("取消", null)
                .setPositiveButton("下一步", (d, w) -> {
                    String pw = e1.getText().toString();
                    String pw2 = e2.getText().toString();
                    if (pw.length() < 6) { toast("密码至少 6 位"); return; }
                    if (!pw.equals(pw2)) { toast("两次密码不一致"); return; }
                    pendingPassword = pw;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/octet-stream");
                    i.putExtra(Intent.EXTRA_TITLE, "F2A-backup-" + stamp() + ".f2abk");
                    startActivityForResult(i, REQ_EXPORT);
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == REQ_EXPORT) {
            Uri uri = data.getData();
            final String pw = pendingPassword;
            pendingPassword = null;
            if (uri == null || pw == null) return;
            final List<Account> snapshot = new ArrayList<>(accounts);
            new Thread(() -> {
                try {
                    String json = Backup.exportBackup(snapshot, pw);
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                    os.close();
                    runOnUiThread(() -> toast("已导出备份文件"));
                } catch (Exception e) {
                    runOnUiThread(() -> toast("导出失败：" + e.getMessage()));
                }
            }).start();
        } else if (requestCode == REQ_IMPORT) {
            Uri uri = data.getData();
            try {
                InputStream is = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
                is.close();
                String json = new String(bo.toByteArray(), StandardCharsets.UTF_8);
                askImportPassword(json);
            } catch (Exception e) {
                toast("读取文件失败");
            }
        }
    }

    private void askImportPassword(final String json) {
        final EditText e = new EditText(this);
        e.setHint("备份密码");
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("输入备份密码")
                .setView(e)
                .setNegativeButton("取消", null)
                .setPositiveButton("导入", (d, w) -> {
                    final String pw = e.getText().toString();
                    new Thread(() -> {
                        try {
                            final List<Account> list = Backup.importBackup(json, pw);
                            runOnUiThread(() -> mergeImported(list));
                        } catch (Exception ex) {
                            runOnUiThread(() -> toast("导入失败：密码错误或文件损坏"));
                        }
                    }).start();
                })
                .show();
    }

    private void mergeImported(List<Account> list) {
        List<Account> cur = vault.load();
        for (Account a : list) {
            boolean found = false;
            for (int i = 0; i < cur.size(); i++) {
                if (cur.get(i).id != null && cur.get(i).id.equals(a.id)) {
                    cur.set(i, a);
                    found = true;
                    break;
                }
            }
            if (!found) cur.add(a);
        }
        vault.save(cur);
        accounts = cur;
        adapter.notifyDataSetChanged();
        updateEmpty();
        toast("已导入 " + list.size() + " 个账户");
    }

    private void confirmDelete(final Account a) {
        new AlertDialog.Builder(this)
                .setTitle("删除账户")
                .setMessage("删除 " + a.label() + "？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, w) -> {
                    List<Account> cur = vault.load();
                    for (int i = cur.size() - 1; i >= 0; i--) {
                        if (cur.get(i).id != null && cur.get(i).id.equals(a.id)) cur.remove(i);
                    }
                    vault.save(cur);
                    accounts = cur;
                    adapter.notifyDataSetChanged();
                    updateEmpty();
                })
                .show();
    }

    private class AccountAdapter extends BaseAdapter {
        @Override public int getCount() { return accounts.size(); }
        @Override public Object getItem(int i) { return accounts.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override
        public View getView(int i, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(MainActivity.this)
                        .inflate(R.layout.row_account, parent, false);
            }
            final Account a = accounts.get(i);
            TextView label = v.findViewById(R.id.rowLabel);
            TextView codeView = v.findViewById(R.id.rowCode);
            CountdownRingView ring = v.findViewById(R.id.rowRing);

            label.setText(a.label());
            long nowSec = System.currentTimeMillis() / 1000L;
            byte[] key = TOTP.base32Decode(a.secret);
            final String code = (key == null) ? "------"
                    : TOTP.generate(key, nowSec, a.period, a.digits, a.algorithm);
            codeView.setText(TOTP.grouped(code));
            int remain = TOTP.secondsRemaining(nowSec, a.period);
            ring.set((float) remain / a.period, remain);

            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("F2A", code));
                    toast("已复制");
                }
            });
            v.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View x) { confirmDelete(a); return true; }
            });
            return v;
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private static String stamp() {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US);
        return f.format(new Date());
    }
}
