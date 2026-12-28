package academy.verification;
import com.academy.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import static org.junit.jupiter.api.Assertions.*;

public class BeanRegistrationTest {
    @Configuration
    @ComponentScan(basePackageClasses = OrderService.class,
        useDefaultFilters = false,
        includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OrderService.class))
    static class Scan {}
    @Configuration
    @Import(Scan.class)
    static class SameName {
        @Bean OrderService orderService() { return new OrderService(); }
    }
    @Configuration
    @Import(Scan.class)
    static class DifferentName {
        @Bean OrderService customOrderService() { return new OrderService(); }
    }
    private AnnotationConfigApplicationContext context(Class<?> config) {
        var context = new AnnotationConfigApplicationContext();
        context.setAllowBeanDefinitionOverriding(false);
        context.register(config);
        context.refresh();
        return context;
    }
    @Test void sameNameUsesFactoryMethod() {
        try (var context = context(SameName.class)) {
            assertEquals(1, context.getBeansOfType(OrderService.class).size());
            assertEquals("orderService", context.getBeanFactory()
                .getBeanDefinition("orderService").getFactoryMethodName());
        }
    }
    @Test void differentNamesAreAmbiguousWithoutSelection() {
        try (var context = context(DifferentName.class)) {
            assertEquals(2, context.getBeansOfType(OrderService.class).size());
            assertThrows(NoUniqueBeanDefinitionException.class,
                () -> context.getBean(OrderService.class));
        }
    }
}
