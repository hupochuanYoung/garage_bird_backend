package com.tothemoon.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

import static com.tothemoon.util.Preconditions.require;

@Component
public class PatchBody {
  private final ObjectMapper mapper;
  private final Validator validator;

  public PatchBody(ObjectMapper mapper, Validator validator) {
    this.mapper = mapper;
    this.validator = validator;
  }

  public Set<String> fields(JsonNode node) {
    require(node != null && node.isObject(), "PATCH requires an object");
    Set<String> fields = new HashSet<>();
    node.fieldNames().forEachRemaining(fields::add);
    return fields;
  }

  public <T> T read(JsonNode node, Class<T> type) {
    Set<String> keys = fields(node);
    Set<String> allowed = new HashSet<>();
    for (var c : type.getRecordComponents()) allowed.add(c.getName());
    require(allowed.containsAll(keys), "Unexpected input field");
    T value = mapper.convertValue(node, type);
    require(validator.validate(value).isEmpty(), "Invalid input");
    return value;
  }
}
