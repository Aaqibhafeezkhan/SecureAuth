package com.example.authenticatorapp;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private EditText accountInput;
    private EditText secretInput;
    private TextView accountLabel;
    private TextView codeView;
    private TextView timerView;
    private Button copyButton;
    private CodeClipboard codeClipboard;
    private String activeSecret;
    private String lastDisplayedCode;

    private final TotpRefreshLoop refreshLoop = new TotpRefreshLoop(
            new TotpRefreshLoop.Scheduler() {
                @Override
                public boolean postDelayed(Runnable callback, long delayMillis) {
                    return handler.postDelayed(callback, delayMillis);
                }

                @Override
                public void removeCallbacks(Runnable callback) {
                    handler.removeCallbacks(callback);
                }
            },
            this::updateTotpDisplay
    );

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE);
        }
        setContentView(R.layout.activity_main);
        accountInput = findViewById(R.id.accountInput);
        secretInput = findViewById(R.id.secretInput);
        accountLabel = findViewById(R.id.accountLabel);
        codeView = findViewById(R.id.codeView);
        timerView = findViewById(R.id.timerView);
        Button saveButton = findViewById(R.id.generateButton);
        Button deleteButton = findViewById(R.id.deleteButton);
        copyButton = findViewById(R.id.copyButton);
        codeClipboard = new CodeClipboard(clipboardAdapter(), schedulerAdapter());
        saveButton.setOnClickListener(v -> saveAccount());
        deleteButton.setOnClickListener(v -> deleteAccount());
        copyButton.setOnClickListener(v -> copyCurrentCode());
        restoreAccount();
    }

    private void restoreAccount() {
        try {
            activeSecret = SecureStorage.loadSecret(this);
            if (activeSecret != null) {
                String account = SecureStorage.loadAccount(this);
                accountInput.setText(account);
                secretInput.setText("");
                accountLabel.setText(account.isEmpty() ? "Authenticator code" : account);
            }
        } catch (Exception e) {
            activeSecret = null;
            Toast.makeText(this, "Could not unlock saved account", Toast.LENGTH_LONG).show();
        }
    }

    private void saveAccount() {
        String secret = secretInput.getText().toString().trim();
        if (secret.isEmpty()) {
            secretInput.setError("Enter a Base32 secret");
            return;
        }
        String enteredAccount = accountInput.getText().toString();
        if (!CredentialValidator.isValidAccountLabel(enteredAccount)) {
            accountInput.setError("Account name must be at most 64 characters without control characters");
            return;
        }
        String account = enteredAccount.trim();
        if (!TotpGenerator.isValidSecret(secret)) {
            secretInput.setError("Enter a valid Base32 TOTP secret");
            return;
        }
        try {
            TotpGenerator.generate(secret, System.currentTimeMillis());
        } catch (Exception e) {
            secretInput.setError("Enter a valid Base32 TOTP secret");
            return;
        }
        try {
            SecureStorage.save(this, account, secret);
        } catch (Exception e) {
            Toast.makeText(this, "Could not save account securely. Please try again.", Toast.LENGTH_LONG).show();
            return;
        }
        activeSecret = secret;
        accountLabel.setText(account.isEmpty() ? "Authenticator code" : account);
        secretInput.setText("");
        Toast.makeText(this, "Account saved securely", Toast.LENGTH_SHORT).show();
        refreshLoop.refreshNow();
    }

    private void deleteAccount() {
        new AlertDialog.Builder(this)
            .setTitle("Delete saved account?")
            .setMessage("This will remove the saved TOTP account and its encrypted secret. This action cannot be undone.")
            .setPositiveButton("Delete", (dialog, which) -> performDeleteAccount())
            .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
            .setCancelable(true)
            .show();
    }

    private void performDeleteAccount() {
        if (codeClipboard != null) {
            codeClipboard.clearIfOurs();
        }
        activeSecret = null;
        accountInput.setText("");
        secretInput.setText("");
        accountLabel.setText("No account configured");
        lastDisplayedCode = null;
        codeView.setText("------");
        codeView.setContentDescription(TotpAccessibilityText.codeDescription(null));
        timerView.setText("Add an account to begin");
        timerView.setContentDescription("Add an account to begin");
        copyButton.setEnabled(false);
        try {
            SecureStorage.clear(this);
            Toast.makeText(this, "Saved account deleted", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not fully delete saved account. Please retry.", Toast.LENGTH_LONG).show();
        }
    }

    private void updateTotpDisplay() {
        if (activeSecret != null) {
            try {
                long now = System.currentTimeMillis();
                String code = TotpGenerator.generate(activeSecret, now);
                codeView.setText(code);
                String codeDescription = TotpAccessibilityText.codeDescription(code);
                codeView.setContentDescription(codeDescription);
                // Announce only at the time-step change, not on every timer tick.
                if (TotpAccessibilityText.shouldAnnounceNewCode(lastDisplayedCode, code)) {
                    codeView.announceForAccessibility("New " + codeDescription.toLowerCase(Locale.ROOT));
                }
                lastDisplayedCode = code;
                long remaining = 30 - ((now / 1000) % 30);
                timerView.setText("Refreshes in " + remaining + "s");
                // Labelled for focus, but no live region: TalkBack must not
                // announce the countdown every second.
                timerView.setContentDescription(
                        TotpAccessibilityText.remainingDescription(remaining));
                copyButton.setEnabled(true);
            } catch (Exception e) {
                lastDisplayedCode = null;
                codeView.setText("Invalid secret");
                codeView.setContentDescription(TotpAccessibilityText.codeDescription(null));
                timerView.setText("Check the Base32 secret");
                timerView.setContentDescription("Check the Base32 secret");
                copyButton.setEnabled(false);
            }
        }
    }

    private void hideTotpDisplay() {
        if (activeSecret != null) {
            // Clear the accessibility labels too, or the stale code stays
            // readable in the accessibility node while backgrounded.
            lastDisplayedCode = null;
            codeView.setText("------");
            codeView.setContentDescription(TotpAccessibilityText.codeDescription(null));
            timerView.setText("Code hidden");
            timerView.setContentDescription("Code hidden");
            copyButton.setEnabled(false);
        }
    }

    private void copyCurrentCode() {
        String code = codeView.getText().toString();
        if (!CodeClipboard.isValidCode(code)) {
            Toast.makeText(this, R.string.no_code_to_copy, Toast.LENGTH_SHORT).show();
            return;
        }
        if (codeClipboard.copy(code, System.currentTimeMillis())) {
            Toast.makeText(this, R.string.code_copied, Toast.LENGTH_SHORT).show();
            copyButton.announceForAccessibility(getString(R.string.code_copied));
        } else {
            Toast.makeText(this, R.string.code_copy_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private TotpRefreshLoop.Scheduler schedulerAdapter() {
        return new TotpRefreshLoop.Scheduler() {
            @Override
            public boolean postDelayed(Runnable callback, long delayMillis) {
                return handler.postDelayed(callback, delayMillis);
            }

            @Override
            public void removeCallbacks(Runnable callback) {
                handler.removeCallbacks(callback);
            }
        };
    }

    private CodeClipboard.Clipboard clipboardAdapter() {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        return new CodeClipboard.Clipboard() {
            @Override
            public String read() {
                if (clipboard == null || !clipboard.hasPrimaryClip()) {
                    return null;
                }
                ClipData clip = clipboard.getPrimaryClip();
                if (clip == null || clip.getItemCount() == 0) {
                    return null;
                }
                CharSequence text = clip.getItemAt(0).getText();
                return text == null ? null : text.toString();
            }

            @Override
            public void write(String text) {
                if (clipboard == null) {
                    throw new IllegalStateException("Clipboard unavailable");
                }
                ClipData clip = ClipData.newPlainText("SecureAuth code", text);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    // Keep the code out of clipboard previews/history where supported.
                    PersistableBundle extras = new PersistableBundle();
                    extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
                    clip.getDescription().setExtras(extras);
                }
                clipboard.setPrimaryClip(clip);
            }

            @Override
            public void clear() {
                if (clipboard == null) {
                    return;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip();
                } else {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""));
                }
            }
        };
    }

    @Override protected void onStart() {
        super.onStart();
        refreshLoop.refreshNow();
        refreshLoop.start();
    }

    @Override protected void onStop() {
        refreshLoop.stop();
        hideTotpDisplay();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (codeClipboard != null) {
            codeClipboard.teardown();
        }
        refreshLoop.stop();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
