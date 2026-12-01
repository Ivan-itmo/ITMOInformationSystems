package ru.itmo.routes.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.Map;
import ru.itmo.routes.dto.AddRouteBetweenLocationsRequest;
import ru.itmo.routes.dto.DeleteLocationRequest;
import ru.itmo.routes.dto.LocationDto;
import ru.itmo.routes.dto.LocationRequest;
import ru.itmo.routes.dto.PageResponse;
import ru.itmo.routes.dto.RouteRequest;
import ru.itmo.routes.dto.RouteResponse;
import ru.itmo.routes.service.RouteManager;
import ru.itmo.routes.service.RouteCrudService;
import ru.itmo.routes.service.ImportHistoryService;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.json.bind.JsonbBuilder;
import ru.itmo.routes.validation.ValidationException;
import ru.itmo.routes.dto.ImportRouteRequest;
import ru.itmo.routes.validation.ParameterValidator;

@RequestScoped
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class RouteResource {
    @Inject
    private RouteManager routeManager;

    @Inject
    private RouteCrudService crud;
    @Inject private ImportHistoryService history;
    @Context private SecurityContext security;

    @POST
    @Path("routes/import")
    public Map<String, Integer> importRoutes(String json) {
        long id = history.start(security.getUserPrincipal().getName());
        try {
            if (json == null || json.length() > 1_000_000) throw new ValidationException("Размер файла не должен превышать 1 МБ");
            ImportRouteRequest[] requests;
            try (var jsonb = JsonbBuilder.create()) { requests = jsonb.fromJson(json, ImportRouteRequest[].class); }
            catch (Exception e) { throw new ValidationException("Некорректный JSON или тип поля"); }
            if (requests == null || requests.length > 1000) throw new ValidationException("Допускается не более 1000 маршрутов");
            return Map.of("added", crud.importRoutes(java.util.Arrays.asList(requests), id));
        }
        catch (RuntimeException e) { history.fail(id, e.getMessage()); throw e; }
    }

    @GET @Path("imports")
    public List<Map<String, Object>> imports() {
        return history.list(security.getUserPrincipal().getName(), security.isUserInRole("ADMIN"));
    }

    @Inject
    private ParameterValidator parameters;

    @GET
    @Path("routes")
    public PageResponse<RouteResponse> findRoutes(
            @QueryParam("page") @DefaultValue("0") String page,
            @QueryParam("size") @DefaultValue("10") String size,
            @QueryParam("filter") String filter,
            @QueryParam("sortBy") @DefaultValue("id") String sortBy,
            @QueryParam("direction") @DefaultValue("asc") String direction
    ) {
        return routeManager.findRoutes(parameters.nonNegativeInt(page, "page"), parameters.positiveInt(size, "size"), filter, sortBy, direction);
    }

    @GET
    @Path("routes/{id}")
    public RouteResponse findRoute(@PathParam("id") String id) {
        return routeManager.findRoute(parameters.positiveLong(id, "id"));
    }

    @POST
    @Path("routes")
    public RouteResponse createRoute(RouteRequest request) {
        return routeManager.createRoute(request);
    }

    @PUT
    @Path("routes/{id}")
    public RouteResponse updateRoute(@PathParam("id") String id, RouteRequest request) {
        return routeManager.updateRoute(parameters.positiveLong(id, "id"), request);
    }

    @DELETE
    @Path("routes/{id}")
    public void deleteRoute(@PathParam("id") String id) {
        routeManager.deleteRoute(parameters.positiveLong(id, "id"));
    }

    @GET
    @Path("locations")
    public List<LocationDto> findLocations() {
        return routeManager.findLocations();
    }

    @GET
    @Path("locations/{id}/usage")
    public Map<String, Long> locationUsage(@PathParam("id") String id) {
        return Map.of("routeCount", routeManager.countLocationRoutes(parameters.positiveLong(id, "id")));
    }

    @DELETE
    @Path("locations/{id}")
    public void deleteLocation(@PathParam("id") String id, DeleteLocationRequest request) {
        routeManager.deleteLocation(parameters.positiveLong(id, "id"), request);
    }

    @POST
    @Path("locations")
    public LocationDto createLocation(LocationRequest request) {
        return routeManager.createLocation(request);
    }

    @GET
    @Path("operations/avg-rating")
    public Map<String, Double> getAverageRating() {
        return Map.of("value", routeManager.getAverageRating());
    }

    @GET
    @Path("operations/count-below-rating")
    public Map<String, Long> countRoutesBelowRating(@QueryParam("rating") String rating) {
        return Map.of("value", routeManager.countRoutesBelowRating(parameters.positiveLong(rating, "rating")));
    }

    @GET
    @Path("operations/unique-ratings")
    public Map<String, List<Long>> getUniqueRatings() {
        return Map.of("value", routeManager.getUniqueRatings());
    }

    @GET
    @Path("operations/shortest-route")
    public RouteResponse getShortestRoute(@QueryParam("fromLocationId") String fromLocationId, @QueryParam("toLocationId") String toLocationId) {
        return routeManager.getShortestRoute(parameters.positiveLong(fromLocationId, "fromLocationId"), parameters.positiveLong(toLocationId, "toLocationId"));
    }

    @POST
    @Path("operations/add-between-locations")
    public RouteResponse addRouteBetweenLocations(AddRouteBetweenLocationsRequest request) {
        return routeManager.addRouteBetweenLocations(request);
    }

}
