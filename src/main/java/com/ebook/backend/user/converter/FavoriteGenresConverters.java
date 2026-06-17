package com.ebook.backend.user.converter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.r2dbc.postgresql.codec.Json;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;

import java.util.List;

public final class FavoriteGenresConverters {

    private static final TypeReference<List<String>> LIST_OF_STRING = new TypeReference<>() {};

    private FavoriteGenresConverters() {}

    @WritingConverter
    public static class ListToJson implements Converter<List<String>, Json> {
        private final ObjectMapper mapper;

        public ListToJson(ObjectMapper mapper) {
            this.mapper = mapper;
        }

        @Override
        public Json convert(List<String> source) {
            if (source == null) {
                return Json.of("[]");
            }
            try {
                return Json.of(mapper.writeValueAsString(source));
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Failed to serialize favoriteGenres to JSON", e);
            }
        }
    }

    @ReadingConverter
    public static class JsonToList implements Converter<Json, List<String>> {
        private final ObjectMapper mapper;

        public JsonToList(ObjectMapper mapper) {
            this.mapper = mapper;
        }

        @Override
        public List<String> convert(Json source) {
            if (source == null) {
                return List.of();
            }
            try {
                List<String> parsed = mapper.readValue(source.asString(), LIST_OF_STRING);
                return parsed == null ? List.of() : parsed;
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Failed to parse favoriteGenres JSON", e);
            }
        }
    }
}
