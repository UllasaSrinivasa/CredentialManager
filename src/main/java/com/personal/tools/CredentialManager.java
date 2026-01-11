package com.personal.tools;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.SecretKeySpec;

public class CredentialManager extends JFrame {

    static final String FILE_NAME = "credentials.enc";
    static SecretKey SECRET_KEY;

    // Tool -> Env -> User -> Password
    static Map<String, Map<String, Map<String, String>>> DATA = new HashMap<>();

    private JComboBox<String> toolCombo;
    private JComboBox<String> envCombo;
    private JComboBox<String> userCombo;
    private JLabel statusLabel;

    public CredentialManager() {
        setTitle("Credential Manager");
        setSize(500, 300);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initUI();
        refreshTools();
    }

    /* =================== UI =================== */

    private void initUI() {
        JPanel panel = new JPanel(new GridLayout(6, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        toolCombo = new JComboBox<>();
        envCombo = new JComboBox<>();
        userCombo = new JComboBox<>();
        statusLabel = new JLabel(" ");

        JButton copyBtn = new JButton("Copy Password");
        JButton addBtn = new JButton("Add New Tool / Environment");

        copyBtn.addActionListener(e -> copyPassword());
        addBtn.addActionListener(e -> openAddDialog());

        toolCombo.addActionListener(e -> updateEnvironments());
        envCombo.addActionListener(e -> updateUsers());

        panel.add(new JLabel("Tool:"));
        panel.add(toolCombo);
        panel.add(new JLabel("Environment:"));
        panel.add(envCombo);
        panel.add(new JLabel("Username:"));
        panel.add(userCombo);
        panel.add(new JLabel(""));
        panel.add(copyBtn);
        panel.add(new JLabel(""));
        panel.add(addBtn);
        panel.add(new JLabel(""));
        panel.add(statusLabel);

        setLayout(new BorderLayout());

        JPanel headerPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        headerPanel.add(createAboutLink());

        add(headerPanel, BorderLayout.NORTH);
        add(panel, BorderLayout.CENTER);
    }

    /* =================== DATA =================== */

    void refreshTools() {
        toolCombo.removeAllItems();
        DATA.keySet().forEach(toolCombo::addItem);
        updateEnvironments();
    }

    private void updateEnvironments() {
        envCombo.removeAllItems();
        userCombo.removeAllItems();

        String tool = (String) toolCombo.getSelectedItem();
        if (tool == null) return;

        DATA.get(tool).keySet().forEach(envCombo::addItem);
        updateUsers();
    }

    private void updateUsers() {
        userCombo.removeAllItems();

        String tool = (String) toolCombo.getSelectedItem();
        String env = (String) envCombo.getSelectedItem();
        if (tool == null || env == null) return;

        DATA.get(tool).get(env).keySet().forEach(userCombo::addItem);
    }

    private void copyPassword() {
        String tool = (String) toolCombo.getSelectedItem();
        String env = (String) envCombo.getSelectedItem();
        String user = (String) userCombo.getSelectedItem();

        if (tool == null || env == null || user == null) {
            statusLabel.setText("Select all fields");
            return;
        }

        String password = DATA.get(tool).get(env).get(user);
        Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(password), null);

        statusLabel.setText("Password copied ✔");
    }

    private void openAddDialog() {
        new AddCredentialDialog(this).setVisible(true);
    }

    /* =================== ADD SCREEN =================== */

    static class AddCredentialDialog extends JDialog {

        JTextField toolField = new JTextField();
        JTextField envField = new JTextField();
        JTextField userField = new JTextField();
        JPasswordField passField = new JPasswordField();

        AddCredentialDialog(CredentialManager parent) {
            super(parent, "Add Credential", true);
            setSize(400, 250);
            setLocationRelativeTo(parent);

            JPanel panel = new JPanel(new GridLayout(5, 2, 10, 10));
            panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

            JButton saveBtn = new JButton("Save");
            JButton cancelBtn = new JButton("Cancel");

            saveBtn.addActionListener(e -> save(parent));
            cancelBtn.addActionListener(e -> dispose());

            panel.add(new JLabel("Tool:"));
            panel.add(toolField);
            panel.add(new JLabel("Environment:"));
            panel.add(envField);
            panel.add(new JLabel("Username:"));
            panel.add(userField);
            panel.add(new JLabel("Password:"));
            panel.add(passField);
            panel.add(saveBtn);
            panel.add(cancelBtn);

            add(panel);
        }

        private void save(CredentialManager parent) {
            String tool = toolField.getText().trim();
            String env = envField.getText().trim();
            String user = userField.getText().trim();
            String pass = new String(passField.getPassword()).trim();

            if (tool.isEmpty() || env.isEmpty() || user.isEmpty() || pass.isEmpty()) {
                JOptionPane.showMessageDialog(this, "All fields required");
                return;
            }

            DATA.putIfAbsent(tool, new HashMap<>());
            DATA.get(tool).putIfAbsent(env, new HashMap<>());
            DATA.get(tool).get(env).put(user, pass);

            saveEncryptedData();
            parent.refreshTools();
            dispose();
        }
    }

    /* =================== ENCRYPTION =================== */

    static void saveEncryptedData() {
        try {
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.ENCRYPT_MODE, SECRET_KEY);

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ObjectOutputStream oos = new ObjectOutputStream(bos);
            oos.writeObject(DATA);
            oos.close();

            byte[] encrypted = cipher.doFinal(bos.toByteArray());
            try (FileOutputStream fos = new FileOutputStream(FILE_NAME)) {
                fos.write(encrypted);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Failed to save credentials");
        }
    }

    static void loadEncryptedData() throws Exception {
        File file = new File(FILE_NAME);
        if (!file.exists()) return;

        byte[] encrypted = new byte[(int) file.length()];
        try (FileInputStream fis = new FileInputStream(file)) {
            fis.read(encrypted);
        }

        Cipher cipher = Cipher.getInstance("AES");
        cipher.init(Cipher.DECRYPT_MODE, SECRET_KEY);
        byte[] decrypted = cipher.doFinal(encrypted);

        ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(decrypted));
        DATA = (Map<String, Map<String, Map<String, String>>>) ois.readObject();
        ois.close();
    }

    static SecretKey generateKey(String password) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] key = sha.digest(password.getBytes("UTF-8"));
        return new SecretKeySpec(key, "AES");
    }

    /* =================== MAIN =================== */

    public static void main(String[] args) {
        try {
            String master = JOptionPane.showInputDialog(null, "Enter Master Password:");
            if (master == null || master.isEmpty()) return;

            SECRET_KEY = generateKey(master);
            loadEncryptedData();

            SwingUtilities.invokeLater(() -> new CredentialManager().setVisible(true));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Invalid password or corrupted file");
        }
    }

    private JLabel createAboutLink() {
        JLabel linkLabel = new JLabel(
                "<html><a href=''>Credential Manager (V1_1)</a></html>"
        );
        linkLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        linkLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                JOptionPane.showMessageDialog(
                        CredentialManager.this,
                        "Author : Ullasa Srinivasa\n"
                                + "Email  : ullasa.srinivasa@tieto.com\n"
                                + "Version: V1_1",
                        "About",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }
        });

        return linkLabel;
    }

}
