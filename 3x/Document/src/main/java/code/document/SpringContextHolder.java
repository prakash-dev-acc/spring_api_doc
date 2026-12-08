package code.document;

import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * @author Prakasha.prusty
 * 02-Mar-2026
 */
@Component
public class SpringContextHolder implements ApplicationContextAware
{
    private static ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext)
    {
        context = applicationContext;
    }

    public static Environment getEnvironment()
    {
        if (context == null)
        {
            LoggerFactory.getLogger(SpringContextHolder.class).info("Documentation is disabled. Ignoring initialization.");
            return null;
        }
        return context.getEnvironment();
    }
}
