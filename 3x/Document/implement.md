# API Documentation Implementation Guide

## Overview
This guide provides comprehensive instructions for implementing API documentation in your Spring Boot application using annotations and the Document Framework.

---

## Annotations Reference

### 1. @Doc (for Entities)

**Purpose:** Define a schema for a class to provide metadata for documentation.

**Key Points:**
- Apply to entity classes representing data models
- Provides metadata: name, description, and version
- Enables documentation generation and data structure understanding

**Use Case:** Entity classes that represent your application's data models

---

### 2. @Doc (for Entity Fields)

**Purpose:** Define properties/fields in entity classes for documentation.

**Key Points:**
- Apply to fields within entity classes
- Provides metadata: name, type, and validation constraints
- Used alongside @Doc for detailed schema information
- Supports validation attributes like minLength, maxLength, pattern

**Supported Attributes:**
- `name` - Property name
- `type` - Data type (String, Integer, Boolean, etc.)
- `description` - Field description
- `nullable` - Whether field can be null
- `unique` - Whether value must be unique
- `minLength` / `maxLength` - String length constraints
- `pattern` - Regex validation pattern
- `isEditable` - Whether field is editable
- `size` - Maximum size constraint

---

### 3. @Doc (for DTOs)

**Purpose:** Define schema for DTO fields and classes for documentation.

**Key Points:**
- Apply to DTO class fields and class itself
- Provides metadata: description, constraints, and example values
- **Best Practice:** Always provide example values for request body generation

**Supported Attributes:**
- `description` - Field or class description
- `required` - Whether field is mandatory
- `example` - Example value for documentation
- `enumClass` - Enum class reference

---

### 4. @APIDoc (for REST API Endpoints)

**Purpose:** Define REST API schema for controller methods.

**Key Points:**
- Apply to controller method annotations
- Documents complete API endpoint metadata
- **Important:** Provide RequestDTO for POST/PUT/PATCH, ResponseDTO for all APIs

**Supported Metadata:**
- Request code (reqCode)
- API name and description
- Headers, query parameters, path variables
- Request and response DTOs
- Example request JSON
- Supported filters
- Authentication requirements
- Content type
- API version information

---

### 5. @Filter (for Filterable APIs)

**Purpose:** Define filters for REST API endpoints.

**Key Points:**
- Used alongside @Doc
- Provides filter metadata: key, type, and description
- Key - filter parameter name
- Type - data type of filter value (String, Integer, Enum, etc.)

**Use Case:** Endpoints that support filtering capabilities

---

### 6. @RestProp (for API Endpoint Properties)

**Purpose:** Define properties for REST API endpoint parameters.

**Key Points:**
- Apply for headers, query parameters, and path variables
- Provides metadata: name, type, required flag, and description
- Enables API structure understanding and documentation

**Supported Attributes:**
- `name` - Property name
- `type` - Data type
- `description` - Property description
- `required` - Whether property is required

---

## Implementation Examples

### Example 1: Entity Class with @Doc and @Doc

```java
@Doc(name = "Collab",
    description = """
        Collab represents a collaborative workspace or environment within the system.
        It serves as a central hub for teams to collaborate, share information, and work together on projects or tasks.
        Each Collab entity contains essential details such as a unique code (Code) that identifies the collab, 
        a descriptive name (Name) for easy recognition, and an optional description (Description) that provides 
        additional context about the collab's purpose or focus.
        The CollabState property indicates the current state of the collab (e.g., active, inactive), 
        while the CollabType property categorizes the collab based on its intended use or functionality.
        Additionally, various boolean properties (IsXT, IsXC, IsXE, IsXV, IsXM, IsXS, IsXVT, IsXRW) 
        may represent specific features or capabilities associated with the collab.
        The TimeZone property specifies the time zone in which the collab operates, 
        facilitating coordination across different geographical locations.
        This entity is crucial for fostering collaboration and enhancing productivity within teams 
        by providing a structured environment for communication and project management.
        
        UniqueConstraint: "Name" And "DeletedId" - This constraint ensures that within the same logical 
        deletion scope (where DeletedId is the same), collab names must be unique.
        """)
public class Collab {

    @Doc(name = "Code", type = "String",
        description = "Unique code for the campaign, must start with a letter and can contain letters, numbers, and underscores. Consecutive underscores are not allowed.",
        nullable = false, unique = true, minLength = "4", maxLength = "48", 
        pattern = "^[a-zA-Z](?!.*__)[a-zA-Z0-9_]+$", isEditable = false)
    private String Code;

    @Doc(name = "Description", type = "String",
        description = "Detailed information about the campaign, optional and can be up to 512 characters long.",
        nullable = true, unique = false, size = "512")
    private String Description;

    @Doc(name = "CollabState", type = "Enum",
        description = "Current state of the collab, which can be either 'Start' or 'Stop'.",
        nullable = false)
    private CollabState CollabState;

    @Doc(name = "CollabType", type = "Enum",
        description = "Category of the collab based on its intended use or functionality.",
        nullable = false)
    private CollabType CollabType;

    @Doc(name = "IsXC", type = "Boolean",
        description = "Indicates whether the collab has the XC feature enabled.")
    private Boolean IsXC;

    @Doc(name = "IsXE", type = "Boolean",
        description = "Indicates whether the collab has the XE feature enabled.")
    private Boolean IsXE;

    @Doc(name = "IsXV", type = "Boolean",
        description = "Indicates whether the collab has the XV feature enabled.")
    private Boolean IsXV;

    @Doc(name = "TimeZone", type = "String",
        description = "Time zone for the collab, specified in IANA time zone format (e.g., 'America/New_York'). This field is optional and can be used to ensure that collab activities are scheduled and executed according to the local time of the target audience.")
    private String TimeZone;
}
```

---

### Example 2: REST API Endpoint with @Doc and @Filter

```java
@APIDoc(reqCode = "CampaignFetch", name = "Campaign Fetch",
    description = "Fetch campaign details. Can fetch single campaign by code or list with filters.",
    request = RequestCampaignFetch.class,
    pathVariables = {
        @RestProp(description = "Unique campaign code", name = "code", type = "String", required = false)
    },
    queryParams = {
        @RestProp(name = "filters", required = false, type = "JSON(Map<String, ArrayList<String>>)", description = "Filtering criteria"),
        @RestProp(name = "orderby", required = false, type = "JSON(ArrayList<HashMap<String, Boolean>>)"),
        @RestProp(name = "limit", required = false, type = "Integer"),
        @RestProp(name = "offset", required = false, type = "Integer"),
        @RestProp(name = "includecount", type = "Boolean", required = false)
    },
    filters = {
        @Filter(key = "byid", type = "Long"),
        @Filter(key = "bycode", type = "String"),
        @Filter(key = "byname", type = "String"),
        @Filter(key = "bynamelike", type = "String"),
        @Filter(key = "bycampaignstate", type = "Enum(Start,Stop)"),
        @Filter(key = "bychannels", type = "Enum(Call, Chat, Email, SMS, Social, Video, Visit, RAWB)")
    }
)
@GetMapping(value = {"/campaign", "/campaign/{code}"})
public ResponseEntity<?> CampaignFetch(
    HttpServletRequest httprequest,
    @RequestHeader(required = false, value = "req_id") String reqid,
    @PathVariable(required = false) String code,
    @RequestParam(required = false) String request,
    @RequestParam(required = false) String filters,
    @RequestParam(required = false) String orderby,
    @RequestParam(required = false) Integer limit,
    @RequestParam(required = false) Integer offset,
    @RequestParam(required = false) Boolean includecount) {
    
    // Business logic to fetch campaign details based on the provided parameters and filters
}
```

---

### Example 3: DTO Class with @Doc

```java
@Doc(description = "Campaign add request")
public class RequestCampaignAdd {

    @Doc(description = "Campaign Code", required = true, example = "CODE_001")
    private String CampaignCode;

    @Doc(description = "Campaign Name", required = true, example = "value")
    private String CampaignName;

    @Doc(description = "Campaign Description", required = true, example = "value")
    private String CampaignDescription;

    @Doc(description = "Channel", required = true, example = "Channel", enumClass = Channel.class)
    private Channel Channel;

    @Doc(description = "Attribute Size", required = true, example = "1")
    private Integer AttributeSize;

    @Doc(description = "Is Rec Addr Unique In Camp", required = true, example = "true")
    private Boolean IsRecAddrUniqueInCamp;

    @Doc(description = "Is Rec Addr Unique In Rec Lst", required = true, example = "true")
    private Boolean IsRecAddrUniqueInRecLst;
}
```

---

## Step-by-Step Implementation Checklist

### Step 1: Annotate Entity Classes
- [ ] Apply `@Doc` annotation to all entity classes
- [ ] Apply `@Doc` annotation to all entity fields
- [ ] Provide meaningful descriptions for all properties
- [ ] Define validation constraints (minLength, maxLength, pattern, etc.)

### Step 2: Annotate DTO Classes
- [ ] Apply `@Doc` annotation to all DTO classes
- [ ] Apply `@Doc` annotation to all DTO fields
- [ ] **Provide example values** for request body generation
- [ ] Mark required fields appropriately

### Step 3: Annotate REST API Endpoints
- [ ] Apply `@Doc` annotation to all controller methods
- [ ] Provide RequestDTO for POST/PUT/PATCH endpoints
- [ ] Provide ResponseDTO for all endpoints
- [ ] Define query parameters, path variables, and headers with `@RestProp`
- [ ] Define available filters with `@Filter`

### Step 4: Configure Dependencies

Add the following dependencies to your `pom.xml`:

```xml
<!-- Thymeleaf for templating -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>

<!-- Document Framework -->
<dependency>
    <groupId>code</groupId>
    <artifactId>DocumentFramework</artifactId>
    <version>1.0.0</version>
    <scope>system</scope>
    <systemPath>D:\Prakasha.prusty\root\4.x\projects\doc\DocumentFramework\target\CODE-APIDocFramework-1.0.0.jar</systemPath>
</dependency>

<!-- Document Generator -->
<dependency>
    <groupId>code</groupId>
    <artifactId>Document</artifactId>
    <version>1.0.0</version>
    <scope>system</scope>
    <systemPath>D:\Prakasha.prusty\root\4.x\projects\doc\Document\target\CODE-APIDoc-1.0.0.jar</systemPath>
</dependency>
```

### Step 5: Enable Documentation in Application Properties

```properties
# Enable API documentation (true for dev/test, false for production)
api.document.enabled=true
```

### Step 6: Configure Documentation Builder

Add the following code to your application startup (e.g., in main method or boot class):

```java
public static void runDocument()
    {

        LinkedHashMap<Class, String> controllers = new LinkedHashMap();
        controllers.put(DiscoveryController.class,"(A) Discovery Apis");
        controllers.put(OAuth2AdminAuthController.class,"(B) OAuth2 Authorize");
        controllers.put(OAuth2UserAuthController.class,"(B) OAuth2 Authorize");
        controllers.put(OAuth2TokenController.class,"(B) OAuth2 Token");
        controllers.put(APIMetaController.class,"(C) INFO APIs");
        controllers.put(AdminController.class, "(D) Admin");
        controllers.put(TenantController.class, "(E) Tenant");
        controllers.put(ApplicationController.class, "(F) Application");
        controllers.put(ScopeController.class, "(G) SCOPE");
        controllers.put(TenantAppController.class, "(H) Tenant Application");
        controllers.put(AppConfigController.class, "(I) App Config Apis");
        controllers.put(TenantUserController.class, "(J) Tenant Apis");
        controllers.put(TenantRoleController.class, "(J) Tenant Apis");
        controllers.put(RoleTemplateController.class, "(K) Role Template Apis");
        controllers.put(AuditController.class,"(L) AuditLog Apis");
        controllers.put(OLFSController.class,"(M) OLFS-STORAGE Apis");
        if(StringUtils.isNotBlank(RuntimeContext.getInstance().getMigrationKey()))
        {
            controllers.clear();
            controllers.put(MigrateController.class,"(X) Migration APis");
        }

        DocumentResource documentResource = DocumentResource.getInstance()
                                                            .appName("NUCLEUS")
                                                            .appVersion("v4.5.1")
                                                            .themeColor(ThemeColor.JADE_GREEN)
                                                            .controllers(controllers)
                                                            .addCommonHeaders(AppConstant.COMMON_HEADERS_GROUP_NAME, List.of(new Header(AppConstant.X_REQ_ID, "String", false, "Request id")))
                                                            .addCommonQueryParam(AppConstant.COMMON_FILTER_PARAMS_GROUP_NAME, List.of(new QueryParam("filters", "JSON String", false, "Filtering criteria.\n FORMAT: {\"bykey\":\"value\", \"bykeylist\":[\"value1\", [\"value1\"]]}"),
                                                                    new QueryParam("orderby", "JSON String", false, "True for Ascending and False for Desending. \n FORMAT: {\"orderkeyname\":\"boolean\"}"),
                                                                    new QueryParam("limit", "Integer", false, "Should positive"),
                                                                    new QueryParam("offset", "Integer", false, "Should be Zero or positive"),
                                                                    new QueryParam("includecount", "boolean", false, "Should be Zero or positive")))
                                                            .defaultResponses(Arrays.stream(RespCode.values())
                                                                            .map(resp -> ResponseModel.create(resp.getCode(), resp.getDescription()))
                                                                            .toList())
                                                            .dtoPackages(List.of("org.vn.nucleus.dto","org.vn.nucleus.stream.event"))
                                                            .entityPackages(List.of("org.vn.nucleus.entity.sys", "org.vn.nucleus.entity.tnt"))
                                                            .addReleaseNote("Release Note V-4.5.1.01",NucleusServiceApplication.class.getResourceAsStream("/release-notes/RN_V_4.5.1.01"))
                                                            .logFileDir(RuntimeContext.getInstance().getConfig().getLoggingConfig().fileDirectory())
                                                            .enumClasses(getEnums());
        DocumentBuilder.getInstance()
                       .build(documentResource);
    }
```

---

## Important Configuration Notes

### Security Settings
- **Do NOT block** CSS and JS files for documentation in interceptors or security filters
- These files are located in `resources/static` folder
- They are required for documentation UI to function properly

### Resource Access
- Documentation entry point: `{application_context_path}/docs`
- Example: `http://localhost:8080/realm-api/docs`

### Environment Recommendation
- **Highly recommended:** Enable documentation for dev/test environments only
- Disable documentation in production by setting `api.document.enabled=false`

---

## Verification and Testing

After building documentation, verify the build was successful by checking the application logs:

### Expected Log Messages

```
INFO: 2026-06-01 11:16:53.712 [ main ]
 at: code.document.impl.DocumentBuilder.build [DocumentBuilder (65)]
 DOC Build method called.....

INFO: 2026-06-01 11:16:53.892 [ main ]
 at: code.document.impl.DocumentBuilder.build [DocumentBuilder (134)]
 DOC Build method completed.....

INFO: 2026-06-01 11:16:53.893 [ main ]
 at: code.document.impl.DocumentBuilder.logDocumentationUrl [DocumentBuilder (160)]
 Documentation URL : https://localhost:10444/realm-api/docs
```

### Access Documentation
1. Verify "DOC Build method completed" message in logs
2. Open browser and navigate to the Documentation URL
3. Explore APIs, Data Models, Changelog, and Logs through the UI

---

## Best Practices Summary

✅ **DO:**
- Provide comprehensive descriptions for all schemas, properties, and APIs
- Include example values in DTO annotations
- Use RequestDTO for POST/PUT/PATCH and ResponseDTO for all endpoints
- Define all query parameters, headers, and path variables
- Enable documentation in development/test environments
- Verify successful documentation build through logs

❌ **DON'T:**
- Block static resources (CSS, JS) in security filters
- Enable documentation in production
- Omit example values from DTOs
- Skip validation constraints
- Forget to register controllers in DocumentBuilder

---

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Documentation not loading | Verify `api.document.enabled=true` is set |
| Static files not loading | Check that CSS/JS files are not blocked by security filters |
| Build fails with errors | Ensure all annotations are properly applied and validated |
| Documentation URL not shown | Check logs for "DOC Build method completed" message |

---

## Additional Resources

- Documentation Framework: CodeFramework JAR
- Document Generator: Document JAR
- Entry Point: `/docs` endpoint
- Log Directory: See `AppProps.LogFileDir` configuration




