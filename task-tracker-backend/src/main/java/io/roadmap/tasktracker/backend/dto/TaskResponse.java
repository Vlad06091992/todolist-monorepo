package io.roadmap.tasktracker.backend.dto;

public record TaskResponse(
        String id,
        UserData user,
        String description,
        Boolean isFinished,
        String createdAt
) {
    public record UserData(String id, String login) {
    }

    public TaskResponse(String id, String userId, String userLogin,
                        String description, Boolean isFinished, String createdAt) {
        this(id, new UserData(userId, userLogin), description, isFinished, createdAt);
    }
}