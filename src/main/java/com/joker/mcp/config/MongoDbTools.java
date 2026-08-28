package com.joker.mcp.config;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Component;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class MongoDbTools {

    private final MongoClient mongoClient;

    private static final Pattern NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+$");

    public MongoDbTools(MongoClient mongoClient) {
        this.mongoClient = mongoClient;
    }

    @McpTool(description = "List all MongoDB database names on the server.")
    public List<String> listMongoDatabases() {
        List<String> databases = new ArrayList<>();
        mongoClient.listDatabaseNames().into(databases);
        return databases;
    }

    @McpTool(description = "List all collection names in the specified MongoDB database.")
    public List<String> listMongoCollections(
            @McpToolParam(description = "The MongoDB database name") String database) {
        validateName(database, "database");
        MongoDatabase db = mongoClient.getDatabase(database);
        List<String> collections = new ArrayList<>();
        db.listCollectionNames().into(collections);
        return collections;
    }

    @McpTool(description = "Query documents from a MongoDB collection. " +
        "Filter uses MongoDB JSON syntax, e.g. {\"status\": \"active\"}. " +
        "Leave filter empty or {} to query all documents. Use limit to control result size.")
    public List<Map<String, Object>> queryMongoCollection(
            @McpToolParam(description = "The MongoDB database name") String database,
            @McpToolParam(description = "The collection name") String collection,
            @McpToolParam(description = "MongoDB JSON filter, e.g. {\"status\": \"active\"}. Use {} for no filter.") String filter,
            @McpToolParam(description = "Maximum number of documents to return, default 20") Integer limit) {
        validateName(database, "database");
        validateName(collection, "collection");

        MongoCollection<Document> coll = mongoClient.getDatabase(database).getCollection(collection);

        Document filterDoc = (filter == null || filter.trim().isEmpty())
                ? new Document()
                : Document.parse(filter);

        int maxLimit = (limit != null && limit > 0) ? Math.min(limit, 100) : 20;

        List<Map<String, Object>> results = new ArrayList<>();
        coll.find(filterDoc).limit(maxLimit).into(results);
        // 将 ObjectId 转为十六进制字符串，避免 Jackson 序列化为 {timestamp, date} 对象
        results.forEach(this::convertObjectIds);
        return results;
    }

    @McpTool(description = "Count documents in a MongoDB collection. " +
        "Filter uses MongoDB JSON syntax, leave empty or {} to count all documents.")
    public long countMongoDocuments(
            @McpToolParam(description = "The MongoDB database name") String database,
            @McpToolParam(description = "The collection name") String collection,
            @McpToolParam(description = "MongoDB JSON filter, e.g. {\"status\": \"active\"}. Use {} to count all.") String filter) {
        validateName(database, "database");
        validateName(collection, "collection");

        MongoCollection<Document> coll = mongoClient.getDatabase(database).getCollection(collection);

        Document filterDoc = (filter == null || filter.trim().isEmpty())
                ? new Document()
                : Document.parse(filter);

        return coll.countDocuments(filterDoc);
    }

    private void validateName(String name, String field) {
        if (name == null || !NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid " + field + " name: " + name);
        }
    }

    private void convertObjectIds(Map<String, Object> map) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof ObjectId) {
                entry.setValue(((ObjectId) value).toHexString());
            } else if (value instanceof Document) {
                convertObjectIds((Document) value);
            } else if (value instanceof List) {
                for (Object item : (List<?>) value) {
                    if (item instanceof Document) {
                        convertObjectIds((Document) item);
                    }
                }
            }
        }
    }
}
