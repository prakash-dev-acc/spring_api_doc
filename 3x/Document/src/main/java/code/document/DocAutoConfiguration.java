package code.document;

import jakarta.annotation.PostConstruct;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * @author Prakasha.prusty
 * 02-Mar-2026
 */
@Configuration
@ComponentScan("code.document")
@ConditionalOnProperty( name = "api.document.enabled",  havingValue = "true", matchIfMissing = true)
public class DocAutoConfiguration
{
    @PostConstruct
    public void postConstruct()
    {
        LoggerFactory.getLogger(DocAutoConfiguration.class).info("DOC AUTO CONFIG LOADED");
    }
    @Bean
    public SpringContextHolder springContextHolder()
    {
        return new SpringContextHolder();
    }
}
