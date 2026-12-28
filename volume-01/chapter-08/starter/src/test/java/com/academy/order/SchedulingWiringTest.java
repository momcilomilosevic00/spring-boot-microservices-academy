package com.academy.order;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import static org.junit.jupiter.api.Assertions.*;
class SchedulingWiringTest {
    static class Fixture {
        @Scheduled(fixedDelay=3600000)
        public void cleanup(){ }
    }
    @Configuration static class Disabled {
        @Bean Fixture fixture(){return new Fixture();}
    }
    @Configuration @EnableScheduling static class Enabled {
        @Bean Fixture fixture(){return new Fixture();}
    }
    @Test void schedulingAnnotationIsRequiredInThisFixture(){
        try(var context=new AnnotationConfigApplicationContext(Disabled.class)){
            assertTrue(context.getBeansOfType(ScheduledTaskHolder.class).isEmpty());
        }
        try(var context=new AnnotationConfigApplicationContext(Enabled.class)){
            var holder=context.getBean(ScheduledTaskHolder.class);
            assertEquals(1,holder.getScheduledTasks().size());
        }
        System.out.println("without EnableScheduling: no holder; with it: one scheduled task");
    }
}
