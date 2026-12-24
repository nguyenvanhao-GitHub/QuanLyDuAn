package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.controller.ChatController;
import vn.qlda.controller.ProjectController;
import vn.qlda.event.AppEvent;
import vn.qlda.event.EventType;
import vn.qlda.model.Project;
import vn.qlda.util.Formats;
import vn.qlda.view.AppWindow;
import vn.qlda.view.Theme;
import vn.qlda.view.component.Card;
import vn.qlda.view.component.ProjectCombo;

/** Màn hình trao đổi theo dự án, tin nhắn đi qua máy chủ Socket. */
public final class ChatPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int MAX_LENGTH = 1000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final transient ChatController chat;
    private final transient ProjectController projects;
    private final ProjectCombo project = new ProjectCombo(null, this::reload);
    private final JTextPane history = new JTextPane();
    private final JTextField input = new JTextField();
    private final JButton send = primaryButton("Gửi", this::sendMessage);
    private final DefaultListModel<String> online = new DefaultListModel<>();

    public ChatPanel(AppWindow window, ChatController chat, ProjectController projects) {
        super(window);
        this.chat = chat;
        this.projects = projects;
        history.setEditable(false);
        history.setBackground(Theme.SURFACE);
        history.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        input.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Nhập tin nhắn rồi nhấn Enter");
        input.addActionListener(event -> sendMessage());

        Card conversation = new Card();
        JScrollPane scroll = new JScrollPane(history);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        conversation.add(scroll, BorderLayout.CENTER);
        JPanel bottom = row(new BorderLayout(8, 0));
        bottom.add(input, BorderLayout.CENTER);
        bottom.add(send, BorderLayout.EAST);
        conversation.add(bottom, BorderLayout.SOUTH);

        Card people = new Card("Đang trực tuyến");
        JList<String> names = new JList<>(online);
        names.setFixedCellHeight(30);
        people.add(names, BorderLayout.CENTER);
        people.setPreferredSize(new Dimension(220, 0));

        JPanel body = row(new BorderLayout(14, 0));
        body.add(conversation, BorderLayout.CENTER);
        body.add(people, BorderLayout.EAST);
        add(leftRow(project), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        updateConnection();
    }

    @Override
    public String title() {
        return "Trao đổi";
    }

    @Override
    public void refresh() {
        projects.loadProjects(loaded -> {
            project.setProjects(loaded);
            reload();
        }, window::showError);
        updateConnection();
    }

    private void reload() {
        Project chosen = project.selectedProject();
        if (chosen == null) {
            return;
        }
        chat.loadHistory(chosen.getId(), messages -> {
            history.setText("");
            messages.forEach(message ->
                    append(message.getSenderName(), message.getContent(), message.getSentAt()));
        }, window::showError);
    }

    @Override
    public void handle(AppEvent event) {
        if (event.type() == EventType.CHAT && isCurrent(event.projectId())) {
            append(event.sender(), event.content(), event.at());
        } else if (event.type() == EventType.PRESENCE || event.type() == EventType.CONNECTION) {
            updateConnection();
        }
    }

    private boolean isCurrent(long projectId) {
        Project chosen = project.selectedProject();
        return chosen != null && chosen.getId() == projectId;
    }

    private void updateConnection() {
        boolean connected = chat.isOnline();
        send.setEnabled(connected);
        input.setEnabled(connected);
        online.clear();
        online.addAll(chat.onlineUsers());
    }

    private void append(String sender, String content, LocalDateTime at) {
        boolean own = sender.equals(chat.actor().getFullName());
        String time = at.toLocalDate().equals(LocalDate.now()) ? TIME.format(at) : Formats.dateTime(at);
        StyledDocument document = history.getStyledDocument();
        try {
            document.insertString(document.getLength(), sender, style(Font.BOLD, own));
            document.insertString(document.getLength(), "  " + time + "\n", timeStyle());
            document.insertString(document.getLength(), content + "\n\n", style(Font.PLAIN, false));
        } catch (BadLocationException e) {
            throw new IllegalStateException(e); // vị trí chèn luôn là cuối văn bản
        }
        history.setCaretPosition(document.getLength());
    }

    private static MutableAttributeSet style(int fontStyle, boolean own) {
        MutableAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setBold(attributes, fontStyle == Font.BOLD);
        StyleConstants.setForeground(attributes, own ? Theme.PRIMARY : Theme.TEXT);
        return attributes;
    }

    private static MutableAttributeSet timeStyle() {
        MutableAttributeSet attributes = new SimpleAttributeSet();
        StyleConstants.setForeground(attributes, Theme.MUTED);
        StyleConstants.setFontSize(attributes, 12);
        return attributes;
    }

    private void sendMessage() {
        String text = input.getText().trim();
        Project chosen = project.selectedProject();
        if (text.isEmpty() || chosen == null) {
            return;
        }
        if (text.length() > MAX_LENGTH) {
            window.showError("Tin nhắn không được dài quá " + MAX_LENGTH + " ký tự.");
        } else if (chat.send(chosen.getId(), text)) {
            input.setText("");
        } else {
            window.showError("Đang mất kết nối tới máy chủ thông báo, tin nhắn chưa được gửi.");
        }
    }
}
