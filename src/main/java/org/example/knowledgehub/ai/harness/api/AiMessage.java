package org.example.knowledgehub.ai.harness.api;

public record AiMessage(Role role, String text) {

    public enum Role { SYSTEM, USER, ASSISTANT }
}
