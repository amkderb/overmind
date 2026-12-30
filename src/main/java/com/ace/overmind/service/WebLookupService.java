package com.ace.overmind.service;

import com.ace.overmind.data.TargetSpec;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** Web hints when something can't be found nearby: DuckDuckGo instant answers + seed maps. */
public final class WebLookupService {
	private static final HttpClient CLIENT = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();

	private WebLookupService() {}

	public static String yHint(String target) {
		String h = TargetSpec.of(target).yHint;
		return h == null ? "" : h;
	}

	public static CompletableFuture<String> search(String query) {
		try {
			String q = URLEncoder.encode(query == null ? "" : query, StandardCharsets.UTF_8);
			String url = "https://api.duckduckgo.com/?q=" + q + "&format=json&no_html=1&skip_disambig=1";
			HttpRequest req = HttpRequest.newBuilder().uri(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build();
			return CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(resp -> {
				if (resp.statusCode() < 200 || resp.statusCode() >= 300) return "web lookup failed (HTTP " + resp.statusCode() + ")";
				return parseAnswer(resp.body());
			}).exceptionally(err -> "web lookup failed (" + shortMessage(err) + ")");
		} catch (Exception e) {
			return CompletableFuture.completedFuture("web lookup failed (" + e.getMessage() + ")");
		}
	}

	private static String parseAnswer(String raw) {
		try {
			JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
			String text = root.has("AbstractText") ? root.get("AbstractText").getAsString() : "";
			if (text != null && !text.isBlank()) return trim(text, 220);
			if (root.has("Answer") && !root.get("Answer").isJsonNull()) {
				String a = root.get("Answer").getAsString();
				if (a != null && !a.isBlank()) return trim(a, 220);
			}
			if (root.has("RelatedTopics") && root.get("RelatedTopics").isJsonArray()) {
				JsonArray arr = root.getAsJsonArray("RelatedTopics");
				for (JsonElement el : arr) {
					if (!el.isJsonObject()) continue;
					JsonObject o = el.getAsJsonObject();
					if (o.has("Text")) return trim(o.get("Text").getAsString(), 220);
				}
			}
			return "no quick answer found";
		} catch (Exception e) {
			return "couldn't read the lookup answer";
		}
	}

	private static String shortMessage(Throwable err) {
		if (err == null) return "unknown";
		Throwable cause = err.getCause() == null ? err : err.getCause();
		String m = cause.getMessage() == null ? cause.toString() : cause.getMessage();
		return m.length() > 80 ? m.substring(0, 80) : m;
	}

	private static String trim(String s, int max) {
		if (s == null) return "";
		String one = s.replaceAll("\\s+", " ").trim();
		return one.length() <= max ? one : one.substring(0, max - 1) + "...";
	}
}
