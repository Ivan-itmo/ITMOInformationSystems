package ru.itmo.routes.dto;

import jakarta.json.bind.annotation.JsonbTypeDeserializer;
import ru.itmo.routes.api.NumberInputDeserializer;

public record ImportRouteRequest(String name, CoordinatesRequest coordinates, LocationRequest from,
        LocationRequest to, @JsonbTypeDeserializer(NumberInputDeserializer.class) Double distance,
        @JsonbTypeDeserializer(NumberInputDeserializer.class) Long rating) { }
