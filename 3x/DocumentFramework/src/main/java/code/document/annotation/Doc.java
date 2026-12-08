package code.document.annotation;

import java.lang.annotation.*;

/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.TYPE})
@Documented
public @interface Doc
{
    /**
     * ================================
     * <p>
     * ===============================
     */
    String name() default "";

    String description() default "";

    String since() default "1.0";

    /**
     * ================================
     * FIELD PROPERTIES FOR DOCUMENTATION
     * ===============================
     */

    /* Validation Attributes */
    int min() default 0;

    int max() default 0;

    int lengthMin() default 0; //Min Length of String

    int lengthMax() default 0; //Min Length of String

    boolean nullable() default true;

    boolean required() default false;

    String pattern() default "";

    String[] allowedValues() default {};

    String defaultValue() default "";

    /* Field Definition Attributes*/
    Class<? extends Enum> enumClass() default Enum.class;

    boolean unique() default false;

    boolean editable() default true;

    boolean hidden() default false;

    boolean autoGenerate() default false;

    String example() default "";

    /* Other Properties */
    String comment() default "";
}
