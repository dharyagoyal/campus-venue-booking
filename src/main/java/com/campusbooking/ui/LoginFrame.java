package com.campusbooking.ui;

import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.Admin;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.Faculty;
import com.campusbooking.model.User;
import com.campusbooking.service.AuthService;
import com.campusbooking.util.BackgroundTaskTracker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;

/**
 * Login window that authenticates users off the EDT using {@link SwingWorker}.
 */
public class LoginFrame extends JFrame {

    private final AuthService authService = new AuthService();
    private final Runnable onFinalExit;

    private final JTextField emailField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JButton loginButton = new JButton("Log In");
    private final JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);

    private boolean loggingIn = false;

    public LoginFrame(Runnable onFinalExit) {
        super("Campus Venue & Event Booking — Login");
        this.onFinalExit = onFinalExit;

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (!loggingIn) {
                    BackgroundTaskTracker.getInstance().beginShutdown();
                    dispose();
                    new Thread(onFinalExit, "AppShutdown").start();
                }
            }
        });

        initLayout();
        pack();
        setMinimumSize(new Dimension(420, 300));
        setLocationRelativeTo(null);
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        JLabel title = new JLabel("Campus Venue & Event Booking", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        form.add(new JLabel("Email:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(emailField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        form.add(new JLabel("Password:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(passwordField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(14, 6, 6, 6);
        form.add(loginButton, gbc);

        root.add(form, BorderLayout.CENTER);

        statusLabel.setForeground(new Color(180, 40, 40));
        root.add(statusLabel, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(loginButton);
        loginButton.addActionListener(e -> attemptLogin());
    }

    private void attemptLogin() {
        if (loggingIn) {
            return;
        }
        String email = emailField.getText().trim();
        char[] password = passwordField.getPassword();

        if (email.isEmpty()) {
            statusLabel.setText("Please enter your email address.");
            java.util.Arrays.fill(password, '\0');
            emailField.requestFocusInWindow();
            return;
        }
        if (password.length == 0) {
            statusLabel.setText("Please enter your password.");
            passwordField.requestFocusInWindow();
            return;
        }

        setFormBusy(true, "Signing in...");

        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() throws Exception {
                return authService.login(email, password);
            }

            @Override
            protected void done() {
                try {
                    User user = get();
                    openDashboard(user);
                    dispose();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setFormBusy(false, "Login interrupted.");
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    if (cause instanceof UnauthorizedActionException) {
                        setFormBusy(false, cause.getMessage());
                    } else if (cause instanceof DataAccessException) {
                        setFormBusy(false, "Database error: " + cause.getMessage());
                    } else {
                        setFormBusy(false, "Unexpected error during login.");
                    }
                    passwordField.setText("");
                    passwordField.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void setFormBusy(boolean busy, String message) {
        loggingIn = busy;
        emailField.setEnabled(!busy);
        passwordField.setEnabled(!busy);
        loginButton.setEnabled(!busy);
        statusLabel.setForeground(busy ? new Color(70, 70, 70) : new Color(180, 40, 40));
        statusLabel.setText(message);
    }

    private void openDashboard(User user) {
        BaseDashboardFrame dashboard;
        if (user instanceof Admin) {
            dashboard = new AdminDashboardFrame(user, onFinalExit);
        } else if (user instanceof ClubLead) {
            dashboard = new ClubLeadDashboardFrame(user, onFinalExit);
        } else if (user instanceof Faculty) {
            dashboard = new FacultyDashboardFrame(user, onFinalExit);
        } else {
            throw new IllegalStateException("Unsupported user role: " + user.getRole());
        }
        dashboard.setVisible(true);
    }
}
