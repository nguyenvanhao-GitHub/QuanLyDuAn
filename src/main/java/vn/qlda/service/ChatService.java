package vn.qlda.service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import vn.qlda.dao.MessageDao;
import vn.qlda.model.ChatMessage;
import vn.qlda.model.Project;
import vn.qlda.model.User;
import vn.qlda.net.ServerBackend;

/** Trao đổi trong dự án; đồng thời là phần nghiệp vụ đứng sau máy chủ Socket. */
public class ChatService implements ServerBackend {

    private static final int HISTORY = 100;
    private static final int MAX_LENGTH = 1000;

    private final MessageDao messageDao;
    private final ProjectService projectService;
    private final AuthService authService;

    public ChatService(MessageDao messageDao, ProjectService projectService, AuthService authService) {
        this.messageDao = messageDao;
        this.projectService = projectService;
        this.authService = authService;
    }

    public List<ChatMessage> history(User actor, long projectId) {
        projectService.getVisible(actor, projectId);
        return messageDao.findRecent(projectId, HISTORY);
    }

    @Override
    public Optional<User> authenticate(String token) {
        return authService.authenticate(token);
    }

    @Override
    public Set<Long> audience(User sender, long projectId) {
        Project project = projectService.getVisible(sender, projectId);
        Set<Long> ids = new HashSet<>();
        ids.add(project.getManagerId());
        projectService.findMembers(sender, projectId).forEach(member -> ids.add(member.getId()));
        return ids;
    }

    @Override
    public ChatMessage saveChat(User sender, long projectId, String content) {
        projectService.getVisible(sender, projectId);
        String text = Validator.requireText(content, "Tin nhắn", MAX_LENGTH);
        return messageDao.insert(new ChatMessage(projectId, sender.getId(), sender.getFullName(), text,
                LocalDateTime.now().withNano(0)));
    }
}
