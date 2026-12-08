package code.document.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({})
@Retention(RetentionPolicy.RUNTIME)
@Documented
/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
public @interface Response
{

    int code();

    String description() default "";

    Class<?> schema() default Void.class;

    String mediaType() default "application/json";

    String example() default "";
}
