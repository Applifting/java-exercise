package cz.applifting.weatherapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class WeatherApiApplicationTests {

    @Autowired
    MockMvc client;

    @Test
    @Order(1)
    void health() throws Exception {
        client.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    @Order(2)
    void weather() throws Exception {
        client.perform(get("/weather?city=Prague,CZ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Prague"));
    }

    @Test
    @Order(3)
    void weatherImperial() throws Exception {
        client.perform(get("/weather?city=Prague,CZ&units=imperial"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temp").exists());
    }

    @Test
    @Order(4)
    void weatherUnknownCity() throws Exception {
        client.perform(get("/weather?city=Atlantis123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @Order(5)
    void addCity() throws Exception {
        client.perform(post("/cities").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Brno,CZ\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @Order(6)
    void deleteCity() throws Exception {
        client.perform(delete("/cities/1?token=admin123"))
                .andExpect(content().json("{\"status\": \"ok\"}", JsonCompareMode.STRICT));
    }

    @Test
    @Order(7)
    void cities() throws Exception {
        client.perform(get("/cities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));
    }
}
