package cz.applifting.weatherapi;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.json.JsonMapper;

@RestController
public class WeatherController {

    static Connection db;
    static HttpClient http = HttpClient.newHttpClient();
    static JsonMapper json = new JsonMapper();

    static {
        try {
            db = DriverManager.getConnection("jdbc:sqlite:" + Constants.DB_PATH);
            db.createStatement().execute("CREATE TABLE IF NOT EXISTS cities (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, created TEXT)");
            db.createStatement().execute("CREATE TABLE IF NOT EXISTS searches (id INTEGER PRIMARY KEY AUTOINCREMENT, city TEXT, searched_at TEXT)");
            if (db.createStatement().executeQuery("SELECT COUNT(*) FROM cities").getInt(1) == 0) {
                for (String c : new String[] {"Prague,CZ", "Barcelona,ES", "Banff,CA", "Dubai,AE"}) {
                    db.createStatement().execute(String.format("INSERT INTO cities (name, created) VALUES ('%s', '%s')", c, LocalDateTime.now()));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static Map<String, Map<String, Object>> cache = new HashMap<>();

    static double kelvinToCelsius(double k) {
        return k - 273.15;
    }

    // old version, keeping just in case
    // static Map getWeather(String city) throws Exception {
    //     String url = OPEN_WEATHER_URL + "?q=" + city + "&appid=" + OPEN_WEATHER_API_KEY + "&units=metric";
    //     return json.readValue(http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
    // }

    @SuppressWarnings("unchecked")
    static Map<String, Object> getWeather(String city, String units) {
        if (cache.containsKey(city)) {
            return cache.get(city);
        }

        String url = Constants.OPEN_WEATHER_URL + "?q=" + city + "&appid=" + Constants.OPEN_WEATHER_API_KEY;
        System.out.println("calling " + url);
        Map<String, Object> data;
        try {
            HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
            data = json.readValue(res.body(), Map.class);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return error;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        if (!data.get("cod").equals(200)) {
            result.put("error", data.get("message"));
        } else {
            Map<String, Object> main = (Map<String, Object>) data.get("main");
            Map<String, Object> sys = (Map<String, Object>) data.get("sys");
            Map<String, Object> wind = (Map<String, Object>) data.get("wind");
            Map<String, Object> weather = ((List<Map<String, Object>>) data.get("weather")).get(0);
            double temp = ((Number) main.get("temp")).doubleValue() - 273;
            double feelsLike = ((Number) main.get("feels_like")).doubleValue() - 273;
            double tempMin = ((Number) main.get("temp_min")).doubleValue() - 273;
            double tempMax = ((Number) main.get("temp_max")).doubleValue() - 273;
            if (units.equals("imperial")) {
                temp = temp * 9 / 5 + 32;
                feelsLike = feelsLike * 9 / 5 + 32;
                tempMin = tempMin * 9 / 5 + 32;
                tempMax = tempMax * 9 / 5 + 32;
            }
            DateTimeFormatter hhmm = DateTimeFormatter.ofPattern("HH:mm");
            result.put("id", data.get("id"));
            result.put("name", data.get("name"));
            result.put("country", sys.get("country"));
            result.put("description", weather.get("description"));
            result.put("icon", weather.get("icon"));
            result.put("temp", (int) temp);
            result.put("feelsLike", (int) feelsLike);
            result.put("temp_min", (int) tempMin);
            result.put("temp_max", (int) tempMax);
            result.put("pressure", main.get("pressure"));
            result.put("humidity", main.get("humidity"));
            result.put("windSpeed", wind.get("speed"));
            result.put("wind_deg", wind.get("deg"));
            result.put("visibility", data.get("visibility"));
            result.put("sunrise", LocalDateTime.ofInstant(Instant.ofEpochSecond(((Number) sys.get("sunrise")).longValue()), ZoneId.systemDefault()).format(hhmm));
            result.put("sunset", LocalDateTime.ofInstant(Instant.ofEpochSecond(((Number) sys.get("sunset")).longValue()), ZoneId.systemDefault()).format(hhmm));
            result.put("units", units);
        }

        cache.put(city, result);
        return result;
    }

    @GetMapping("/health")
    public Map<String, Object> health() throws Exception {
        String url = Constants.OPEN_WEATHER_URL + "?q=Prague,CZ&appid=" + Constants.OPEN_WEATHER_API_KEY;
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "ok");
        result.put("upstream", url);
        result.put("upstream_status", res.statusCode());
        result.put("cached", cache.size());
        return result;
    }

    @GetMapping("/weather")
    public Map<String, Object> weather(@RequestParam(required = false) String city, @RequestParam(defaultValue = "metric") String units) throws Exception {
        db.createStatement().execute(
                "INSERT INTO searches (city, searched_at) VALUES ('" + city + "', '" + LocalDateTime.now() + "')");
        return getWeather(city, units);
    }

    @GetMapping("/cities")
    public List<Map<String, Object>> cities(@RequestParam(defaultValue = "") String search) throws Exception {
        ResultSet rows = db.createStatement().executeQuery("SELECT id, name FROM cities WHERE name LIKE '%" + search + "%'");
        List<Map<String, Object>> result = new ArrayList<>();
        while (rows.next()) {
            int searches = db.createStatement().executeQuery("SELECT COUNT(*) FROM searches WHERE city = '" + rows.getString(2) + "'").getInt(1);
            Map<String, Object> city = new LinkedHashMap<>();
            city.put("id", rows.getInt(1));
            city.put("name", rows.getString(2));
            city.put("searches", searches);
            city.put("weather", getWeather(rows.getString(2), "metric"));
            result.add(city);
        }
        return result;
    }

    @PostMapping("/cities")
    public Map<String, Object> addCity(@RequestBody Map<String, Object> body) throws Exception {
        String name = (String) body.get("name");
        db.createStatement().execute(String.format("INSERT INTO cities (name, created) VALUES ('%s', '%s')", name, LocalDateTime.now()));
        return Map.of("status", "ok");
    }

    @DeleteMapping("/cities/{id}")
    public Map<String, Object> deleteCity(@PathVariable String id, @RequestParam(defaultValue = "") String token) throws Exception {
        if (!token.equals(Constants.ADMIN_TOKEN)) {
            return Map.of("error", "unauthorized");
        }
        db.createStatement().execute("DELETE FROM cities WHERE id = " + id);
        return Map.of("status", "ok");
    }
}
