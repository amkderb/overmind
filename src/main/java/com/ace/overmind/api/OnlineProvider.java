package com.ace.overmind.api;

import com.ace.overmind.config.ModConfig;
import com.ace.overmind.data.ChatMessage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** OpenAI-compatible chat completions. OverMind defaults to OpenRouter (https://openrouter.ai/api/v1); any OpenAI-compatible base URL also works. */
public final class OnlineProvider implements Provider {
	@Override
	public String id() {
		return "online";
	}

	@Override
	public boolean isConfigured(ModConfig cfg) {
		return cfg.apiKey != null && !cfg.apiKey.isBlank();
	}

	@Override
	public CompletableFuture<String> complete(List<ChatMessage> messages, ModConfig cfg) {
		String base = cfg.onlineBaseUrl == null ? "" : cfg.onlineBaseUrl.trim();
		while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
		String url = base.endsWith("/chat/completions") ? base : base + "/chat/completions";

		JsonObject body = new JsonObject();
		body.addProperty("model", cfg.onlineModel);
		body.add("messages", HttpJson.messagesJson(messages));
		body.addProperty("temperature", 0.7);

		return HttpJson.postJson(url, cfg.apiKey, body, Duration.ofSeconds(60))
				.thenApply(OnlineProvider::parseReply);
	}

	private static String parseReply(String raw) {
		try {
			JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
			JsonArray choices = root.getAsJsonArray("choices");
			if (choices == null || choices.isEmpty()) throw new IllegalStateException("no choices in response");
			JsonObject first = choices.get(0).getAsJsonObject();
			JsonObject message = first.getAsJsonObject("message");
			if (message == null || !message.has("content")) throw new IllegalStateException("no message content");
			JsonElement content = message.get("content");
			return content.isJsonNull() ? "" : content.getAsString();
		} catch (Exception e) {
			throw new RuntimeException("Bad online AI response: " + e.getMessage());
		}
	}
}
