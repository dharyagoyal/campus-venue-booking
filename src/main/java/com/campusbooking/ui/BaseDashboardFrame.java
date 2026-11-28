package com.campusbooking.ui;

import com.campusbooking.model.User;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

/**
 * Shared dashboard window layout with a header, sidebar navigation, and CardLayout content area.
 */
public abstract class BaseDashboardFrame extends JFrame {

    protected final User currentUser;
    private final Runnable onFinalExit;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final JPanel sidebarPanel = new JPanel();
    private final JPanel headerRightPanel = new JPanel();

    protected BaseDashboardFrame(User currentUser, Runnable onFinalExit) {
        super("Campus Venue & Event Booking — " + currentUser.getDashboardTitle());
        this.currentUser = currentUser;
        this.onFinalExit = onFinalExit;

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleWindowClose();
            }
        });

        initShell();
        setSize(900, 580);
        setMinimumSize(new Dimension(760, 480));
        setLocationRelativeTo(null);
    }

    private void initShell() {
        JPanel root = new JPanel(new BorderLayout());

        // Header bar
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(220, 220, 220)),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));

        JLabel userInfo = new JLabel(
                currentUser.getDashboardTitle() + "  |  " + currentUser.getName()
                        + " (" + currentUser.getRole() + ")");
        userInfo.setFont(userInfo.getFont().deriveFont(Font.BOLD, 14f));
        header.add(userInfo, BorderLayout.WEST);

        headerRightPanel.setLayout(new BoxLayout(headerRightPanel, BoxLayout.X_AXIS));
        JButton logoutButton = new JButton("Log Out");
        logoutButton.addActionListener(e -> handleLogout());
        headerRightPanel.add(logoutButton);
        header.add(headerRightPanel, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);

        // Sidebar
        sidebarPanel.setLayout(new BoxLayout(sidebarPanel, BoxLayout.Y_AXIS));
        sidebarPanel.setPreferredSize(new Dimension(210, 0));
        sidebarPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(220, 220, 220)),
                BorderFactory.createEmptyBorder(16, 12, 16, 12)));
        root.add(sidebarPanel, BorderLayout.WEST);

        // Main content area
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        root.add(contentPanel, BorderLayout.CENTER);

        setContentPane(root);
    }

    protected void addHeaderWidget(javax.swing.JComponent component) {
        headerRightPanel.add(component, 0);
        headerRightPanel.add(Box.createHorizontalStrut(12), 1);
    }

    protected void addNavItem(String cardName, String buttonLabel, JPanel panel) {
        contentPanel.add(panel, cardName);

        JButton navButton = new JButton(buttonLabel);
        navButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        navButton.setHorizontalAlignment(SwingConstants.LEFT);
        navButton.addActionListener(e -> cardLayout.show(contentPanel, cardName));

        sidebarPanel.add(navButton);
        sidebarPanel.add(Box.createVerticalStrut(8));
    }

    protected void showCard(String cardName) {
        cardLayout.show(contentPanel, cardName);
    }

    protected JPanel createPlaceholderPanel(String screenTitle, String summary) {
        JPanel wrapper = new JPanel(new GridBagLayout());
        JPanel box = new JPanel(new GridLayout(0, 1, 0, 8));
        box.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JLabel titleLabel = new JLabel(screenTitle, SwingConstants.CENTER);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 20f));

        JLabel badgeLabel = new JLabel("Coming in Phase 6", SwingConstants.CENTER);
        badgeLabel.setFont(badgeLabel.getFont().deriveFont(Font.BOLD, 13f));
        badgeLabel.setForeground(new Color(45, 105, 190));

        JLabel summaryLabel = new JLabel(summary, SwingConstants.CENTER);
        summaryLabel.setForeground(new Color(95, 95, 95));

        box.add(titleLabel);
        box.add(badgeLabel);
        box.add(summaryLabel);
        wrapper.add(box);
        return wrapper;
    }

    /**
     * Hook for subclasses to stop background workers without blocking the EDT (used on logout).
     */
    protected void stopWorkersAsync() {
        // Default no-op
    }

    /**
     * Hook for subclasses to stop background workers before final shutdown (runs off the EDT).
     */
    protected void stopWorkersBlocking() {
        // Default no-op
    }

    private void handleLogout() {
        stopWorkersAsync();
        dispose();
        new LoginFrame(onFinalExit).setVisible(true);
    }

    private void handleWindowClose() {
        dispose();
        new Thread(() -> {
            stopWorkersBlocking();
            onFinalExit.run();
        }, "AppShutdown").start();
    }
}
