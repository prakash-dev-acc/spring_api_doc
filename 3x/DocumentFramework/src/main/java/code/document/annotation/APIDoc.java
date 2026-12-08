package code.document.annotation;

import java.lang.annotation.*;

/**
 * This annotation is used to define a REST API schema for a method in a controller class.
 * It provides metadata about the API endpoint, such as its request code, name, description, headers, query parameters, path variables,
 * request and response DTOs, example request JSON, additional information, supported filters,
 * authentication requirements, content type, and version since it was introduced.
 * Note: Provide RequestDTO for POST/PUT/PATCH APIs, and ResponseDTO for all APIs, so that RequestBody and ResponseBody can be generated in documentation.
 * This annotation should be applied to methods in controller classes that represent REST API endpoints.
 *
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface APIDoc
{
    // Unique Request Code
    String reqCode();

    // API Display Name
    String name();

    // API Description
    String description() default "";

    // Request DTO
    Class<?> request() default Void.class;

    // Common Headers
    RestProp[] headers() default {};

    String headersGroupName() default "";

    // Query Parameters
    RestProp[] queryParams() default {};

    /**
     * Declares the fields for application/x-www-form-urlencoded (or multipart)
     * request bodies — analogous to queryParams() but for form-encoded bodies.
     */
    RestProp[] formParams() default {};

    String queryParamsGroupName() default "";

    // Path Variables
    RestProp[] pathVariables() default {};

    //Responses
    Response[] responses() default {};

    int[] defaultResponses() default {};

    // Example Request JSON
    String exampleRequest() default "";

    // Additional Notes
    String additionalInfo() default "";

    Filter[] filters() default {};

    ContentType contentType() default ContentType.JSON;

    AuthType authType() default AuthType.BEARER;

    // API Since Version
    String since() default "";
}
