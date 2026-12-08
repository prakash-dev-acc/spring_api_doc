package code.document.annotation;

import java.lang.annotation.*;

/**
 * This annotation is used along with @RestSchema to define a filter for a REST API endpoint. It provides metadata about the filter, such as its key, type, and description.
 * The key represents the name of the filter parameter, while the type indicates the data type of the filter value (e.g., String, Integer, etc.). The description provides additional information about the filter and its purpose.
 * This annotation should be applied to methods in controller classes that represent REST API endpoints, and it helps in generating documentation and understanding the available filters for the API.
 *
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Filter
{
    String key();

    String type();

    String description() default "";
}
