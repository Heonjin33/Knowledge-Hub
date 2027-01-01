package org.example.knowledgehub.ai.harness.api;

public sealed interface AiStreamEvent {

    record Delta(String text) implements AiStreamEvent {}

    record Completed(AiResult result) implements AiStreamEvent {}
}
