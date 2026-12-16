package com.xstream.player;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;

/** Encrypted local storage for saved Xtream account credentials. */
public final class XtreamAccountStore {
    public static final class SavedAccount {
        public final String server, username, password;
        SavedAccount(String server, String username, String password) {
            this.server = server; this.username = username; this.password = password;
        }
        public String label() { return username + " • " + server; }
    }

    private static final String PREFS = "xstream_secure_accounts";
    private static final String VALUE = "encrypted_accounts";
    private static final String ALIAS = "xstream_xtream_accounts_key";
    private XtreamAccountStore() {}

    public static synchronized ArrayList<SavedAccount> load(Context context) throws Exception {
        String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(VALUE, "");
        ArrayList<SavedAccount> result = new ArrayList<>();
        if (encoded == null || encoded.isEmpty()) return result;
        byte[] packed = Base64.decode(encoded, Base64.NO_WRAP);
        if (packed.length < 13) throw new Exception("Data akun tersimpan tidak valid.");
        byte[] iv = new byte[12];
        System.arraycopy(packed, 0, iv, 0, iv.length);
        byte[] encrypted = new byte[packed.length - iv.length];
        System.arraycopy(packed, iv.length, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, iv));
        JSONArray array = new JSONArray(new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8));
        for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.optJSONObject(i);
            if (row == null) continue;
            String server = row.optString("server", "");
            String username = row.optString("username", "");
            String password = row.optString("password", "");
            if (!server.isEmpty() && !username.isEmpty()) result.add(new SavedAccount(server, username, password));
        }
        return result;
    }

    public static synchronized void save(Context context, String server, String username, String password) throws Exception {
        ArrayList<SavedAccount> accounts = load(context);
        ArrayList<SavedAccount> updated = new ArrayList<>();
        for (SavedAccount account : accounts) {
            if (!account.server.equalsIgnoreCase(server) || !account.username.equals(username)) updated.add(account);
        }
        updated.add(0, new SavedAccount(server, username, password));
        JSONArray array = new JSONArray();
        for (SavedAccount account : updated) {
            JSONObject row = new JSONObject();
            row.put("server", account.server);
            row.put("username", account.username);
            row.put("password", account.password);
            array.put(row);
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey());
        byte[] encrypted = cipher.doFinal(array.toString().getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        byte[] packed = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, packed, 0, iv.length);
        System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
        boolean stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(VALUE, Base64.encodeToString(packed, Base64.NO_WRAP)).commit();
        if (!stored) throw new Exception("Gagal menyimpan akun di perangkat.");
    }

    public static synchronized boolean remove(Context context, String server, String username) throws Exception {
        ArrayList<SavedAccount> accounts = load(context);
        ArrayList<SavedAccount> kept = new ArrayList<>();
        boolean removed = false;
        for (SavedAccount account : accounts) {
            if (account.server.equalsIgnoreCase(server) && account.username.equals(username)) {
                removed = true;
            } else {
                kept.add(account);
            }
        }
        if (!removed) return false;
        JSONArray array = new JSONArray();
        for (SavedAccount account : kept) {
            JSONObject row = new JSONObject();
            row.put("server", account.server);
            row.put("username", account.username);
            row.put("password", account.password);
            array.put(row);
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey());
        byte[] encrypted = cipher.doFinal(array.toString().getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        byte[] packed = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, packed, 0, iv.length);
        System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
        boolean stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(VALUE, Base64.encodeToString(packed, Base64.NO_WRAP)).commit();
        if (!stored) throw new Exception("Gagal memperbarui daftar akun.");
        return true;
    }

    /** Explicit recovery only: clears the encrypted account blob and its Keystore key. */
    public static synchronized void reset(Context context) throws Exception {
        boolean stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(VALUE).commit();
        if (!stored) throw new Exception("Gagal menghapus data akun tersimpan.");
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) store.deleteEntry(ALIAS);
    }

    private static SecretKey getKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}