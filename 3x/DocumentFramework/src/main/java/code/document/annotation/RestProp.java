package code.document.annotation;

import java.lang.annotation.*;

/**
 * This annotation is used to define properties for a REST API endpoint. It provides metadata about the properties, such as their name, type, whether they are required, and a description.
 * This annotation can be used for headers, query parameters, and path variables in a REST API schema defined by the @RestSchema annotation. It helps in generating documentation and understanding the structure of the API endpoint.
 * This annotation should be applied to methods in controller classes that represent REST API endpoints.
 *
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@Documented
public @interface RestProp
{
    String name();

    String type();

    boolean required() default true;

    String description() default "";

    String size() default "";
}
