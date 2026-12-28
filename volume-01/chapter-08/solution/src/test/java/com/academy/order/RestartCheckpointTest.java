package com.academy.order;
import com.academy.order.dto.*;
import com.academy.order.service.OrderService;
import java.util.List;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.NONE)
@EnabledIfSystemProperty(named="academy.restart.phase",matches="write|read")
@org.springframework.test.context.ContextConfiguration(
    initializers=DatabaseTestSupport.RestartInitializer.class)
class RestartCheckpointTest {
    @Autowired OrderService service;
    @Autowired JdbcTemplate jdbc;
    @Test void databaseRestartCheckpoint() throws Exception {
        String phase=System.getProperty("academy.restart.phase");
        Path file=Path.of("target/restart-id.txt");
        var req=new CreateOrderRequest(List.of(new CreateOrderItemRequest("RestartLaptop",4)));
        String key="academy-ch06-restart";
        if(phase.equals("write")){
            jdbc.update("delete from idempotency_keys where request_key=?",key);
            var created=service.createOrder(key,req);
            Files.createDirectories(file.getParent());
            Files.writeString(file,created.id().toString());
            System.out.println("restart checkpoint WRITE id="+created.id());
        }else{
            var expected=Long.parseLong(Files.readString(file));
            var replay=service.createOrder(key,req);
            assertEquals(expected,replay.id());
            assertEquals(4,replay.items().getFirst().quantity());
            assertEquals(3L,jdbc.queryForObject("select count(*) from databasechangelog",Long.class));
            assertEquals(1L,jdbc.queryForObject("select count(*) from idempotency_keys where request_key=?",Long.class,key));
            assertEquals(1L,jdbc.queryForObject("select count(*) from orders where id=?",Long.class,expected));
            System.out.println("restart checkpoint READ unchanged id="+expected+", 3 changesets");
        }
    }
}
