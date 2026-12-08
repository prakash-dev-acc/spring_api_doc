/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.impl;

/**
 * @author Prakasha.prusty
 * 18-May-2026
 */

import code.document.SpringContextHolder;
import code.document.annotation.*;
import code.document.fw.ApiMeta;
import code.document.fw.FieldMeta;
import code.document.fw.ResponseCodeMeta;
import code.document.fw.ResponseModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.*;
import java.time.temporal.Temporal;
import java.util.*;

class ApiDocBuilder
{
    private final Logger _logger = LoggerFactory.getLogger(ApiDocBuilder.class);


    public List<ApiMeta> getApiMetaList(Class controller, String groupname)
    {
        try
        {
            List<ApiMeta> apiMetaList1 = buildApiMeta(controller);
            apiMetaList1.forEach(a -> a.setGroupName(groupname));
            return apiMetaList1;

        } catch (Exception e)
        {
            _logger.error("controller:{} groupName:{}", controller.getSimpleName(), groupname);
            throw e;
        }
    }

    private List<ApiMeta> buildApiMeta(Class clz)
    {
        List<ApiMeta> apiMetaList = new ArrayList<>();

        String basePath = getRequestMappingPath(clz);

        for (Method m : getAllMethods(clz))
        {
            if (m.getAnnotation(APIDoc.class) == null)
            {
                continue;
            }
            ApiMeta apimeta = build(m, basePath);
            if (apimeta != null)
            {
                apiMetaList.add(apimeta);
            }
        }
        apiMetaList = apiMetaList.stream()
                                 .sorted((a, b) ->
                                 {
                                     String aName = a.getReqCode() == null ? "" : a.getReqCode();
                                     String bName = b.getReqCode() == null ? "" : b.getReqCode();

                                     // same prefix -> shorter first
                                     if (aName.startsWith(bName) || bName.startsWith(aName) || getFirstWord(aName).equals(getFirstWord(bName)))
                                     {
                                         return Integer.compare(aName.length(), bName.length());
                                     }

                                     // otherwise alphabetical
                                     return aName.compareToIgnoreCase(bName);
                                 })
                                 .toList();
        return apiMetaList;
    }


    /**
     * METHOD FOR BUILDING API-DOCUMENTATION
     *
     * @param method
     * @return
     */
    private ApiMeta build(Method method, String basePath)
    {
        try
        {
            APIDoc apiDoc = method.getAnnotation(APIDoc.class);

            if (apiDoc == null)
            {
                return null;
            }

            /* Creating ApiMeta Object */
            ApiMeta meta = new ApiMeta();
            meta.setMethod(getHttpMethod(method));
            meta.setReqCode(apiDoc.reqCode());
            meta.setName(apiDoc.name());
            meta.setUrl(getApiURL(method, basePath));
            meta.setDescription(apiDoc.description());
            meta.setAdditionalInfo(apiDoc.additionalInfo());
            meta.setHeaders(buildRestProps(apiDoc.headers()));
            meta.setContentType(apiDoc.contentType());
            //appending header
            addCommonHeaders(meta, apiDoc);
            if (apiDoc.headersGroupName() != null && !apiDoc.headersGroupName()
                                                            .isBlank())
            {
                meta.setHeaders(DocumentResource.getInstance()
                                                .getCommonHeader(apiDoc.headersGroupName()));
            }
            //appending Path Variables
            meta.setPathVariables(buildRestProps(apiDoc.pathVariables()));
            //appending queryParams
            meta.setQueryParams(buildRestProps(apiDoc.queryParams()));
            if (apiDoc.queryParamsGroupName() != null && !apiDoc.queryParamsGroupName()
                                                                .isBlank())
            {
                meta.setQueryParams(DocumentResource.getInstance()
                                                    .getCommonpQueryParams(apiDoc.queryParamsGroupName()));
            }

            //appending Form Params (for x-www-form-urlencoded / multipart bodies)
            if (apiDoc.contentType()
                      .isForm())
            {
                meta.setFormParams(buildRestProps(apiDoc.formParams()));
            }
            //appending filter
            meta.setFilterInfos(buildFilters(apiDoc.filters()));
            meta.setExampleRequest(apiDoc.exampleRequest());

            //creating requestBody
            if (!"get".equals(meta.getMethod()
                                  .toLowerCase()))
            {
                // Build Request DTO
                if (apiDoc.request() != null && apiDoc.request() != Void.class)
                {
                    meta.setRequestBody(buildFields(apiDoc.request(), new HashSet<>()));
                }
            }
            //Request Example
            meta.setExampleRequest(buildExampleRequest(meta));

            //---- Response layer: codes, body (from schema), example ----
            buildResponses(meta, apiDoc);

            return meta;
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
            return null;
        }
    }

    /**
     * Builds the response documentation (status codes table, response body fields,
     * and example response JSON) from the @Response[] declared via
     *
     * @APIDoc(responces = {...}).
     * <p>
     * All declared responses become rows in the "Response Codes" table.
     * The first 2xx response (falling back to the first response overall) is treated
     * as the "primary" response used to derive the Response Body field table and the
     * Example Response JSON block — mirroring how request() drives requestBody/exampleRequest.
     */
    private void buildResponses(ApiMeta meta, APIDoc apiDoc)
    {
        Response[] responses = apiDoc.responses();
        try
        {
            List<ResponseCodeMeta> codes = new ArrayList<>();
            Response primary = null;
            if (responses != null || responses.length > 0)
            {
                for (Response r : responses)
                {
                    if (r == null)
                    {
                        continue;
                    }

                    codes.add(new ResponseCodeMeta(r.code(), r.description()));

                    if (primary == null && r.code() >= 200 && r.code() < 300)
                    {
                        primary = r;
                    }
                }
            }

            if (apiDoc.defaultResponses() != null && apiDoc.defaultResponses().length > 0)
            {
                DocumentResource documentResource = DocumentResource.getInstance();
                Set<Integer> addedCodes = new HashSet<>();
                if (!codes.isEmpty())
                {
                    codes.forEach(c -> addedCodes.add(c.getCode()));
                }
                for (int i : apiDoc.defaultResponses())
                {
                    if (addedCodes.add(i))
                    {
                        ResponseModel model = documentResource.getResponceModelForCode(i);
                        if (model != null)
                        {
                            codes.add(new ResponseCodeMeta(model.getCode(), model.getDescription()));
                        }
                    }
                }
            }
            if (codes.isEmpty())
            {
                return;
            }

            if (responses != null && responses.length > 0 && primary == null)
            {
                primary = responses[0];
            }

            meta.setResponseCodes(codes);

            if (primary != null)
            {
                if (primary.example() != null && !primary.example()
                                                         .isBlank())
                {
                    meta.setExampleResponse(primary.example());
                }
                else if (primary.schema() != null && primary.schema() != Void.class)
                {
                    List<FieldMeta> responseDto = buildFields(primary.schema(), new HashSet<>());
                    if (responseDto != null && !responseDto.isEmpty())
                    {
                        meta.setExampleResponse(buildJsonExample(responseDto));
                    }
                }
            }
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
        }
    }

    private void addCommonHeaders(ApiMeta meta, APIDoc apiDoc)
    {
        if (apiDoc == null)
        {
            return;
        }
        if (apiDoc.authType() != null && apiDoc.authType() != AuthType.NONE)
        {
            meta.addHeader("Authorization", "String", true, apiDoc.authType()
                                                                  .name());
        }
        meta.addHeader("Content-Type", "String", true, apiDoc.contentType()
                                                             .toString());
//        meta.addHeader("req_id", "String", false, "Unique request identifier");
    }

    private List<FieldMeta> buildFilters(Filter[] filters)
    {
        if (filters == null || filters.length == 0)
        {
            return null;
        }

        return Arrays.stream(filters)
                     .map(f -> new FieldMeta(f.key(), f.type(), false, null))
                     .toList();
    }

    private List<FieldMeta> buildRestProps(RestProp[] props)
    {
        List<FieldMeta> list = new ArrayList<>();
        try
        {
            if (props == null)
            {
                return list;
            }
            for (RestProp prop : props)
            {
                if (prop == null)
                {
                    continue;
                }

                FieldMeta fieldMeta = new FieldMeta();

                fieldMeta.setName(prop.name());
                fieldMeta.setType(prop.type());
                fieldMeta.setRequired(prop.required());
                fieldMeta.setDescription(prop.description());
                fieldMeta.setSize(prop.size());

                list.add(fieldMeta);
            }
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
        }
        return list;
    }

    //find request body / response body (shared: both requestDTO and response schema use @Doc fields)
    private List<FieldMeta> buildFields(Class<?> clazz, Set<Class<?>> visited)
    {
        List<FieldMeta> list = new ArrayList<>();
        try
        {
            if (clazz == null)
            {
                return list;
            }
            // prevent cyclic recursion
            if (visited.contains(clazz))
            {
                return list;
            }
            visited.add(clazz);

            Field[] fields = DocBuilderHelper.getAllFields(clazz);

            for (Field field : fields)
            {
                try
                {
                    // ignore /transient
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers()))
                    {
                        continue;
                    }
                    if (!field.isAnnotationPresent(Doc.class))
                    {
                        continue;
                    }

                    Doc schema = field.getAnnotation(Doc.class);

                    if (schema.hidden())
                    {
                        continue;
                    }

                    FieldMeta fieldMeta = new FieldMeta();

                    fieldMeta.setName(field.getName());
                    fieldMeta.setRequired(schema.required());
                    fieldMeta.setSize(DocBuilderHelper.getResolvedSize(schema));
                    fieldMeta.setDescription(DocBuilderHelper.buildDescrription(schema));
                    fieldMeta.setType(field.getType()
                                           .getSimpleName());
                    fieldMeta.setExample(schema.example());
                    //type
                    Class<?> fieldType = field.getType();

                    // nested object
                    // Collection/List support
                    if (Collection.class.isAssignableFrom(fieldType))
                    {
                        Type genericType = field.getGenericType();

                        if (genericType instanceof ParameterizedType)
                        {
                            ParameterizedType pt = (ParameterizedType) genericType;

                            Type[] actualTypes = pt.getActualTypeArguments();

                            if (actualTypes.length > 0 && actualTypes[0] instanceof Class)
                            {
                                Class<?> genericClass = (Class<?>) actualTypes[0];

                                List<FieldMeta> innerFields = buildFields(genericClass, visited);

                                if (innerFields != null && !innerFields.isEmpty())
                                {
                                    fieldMeta.setInnerFieldMeta(innerFields);
                                }

                                fieldMeta.setType("List<" + genericClass.getSimpleName() + ">");
                            }
                        }
                    }
                    // Normal nested object
                    else
                    {
                        if (isComplexObject(fieldType))
                        {
                            List<FieldMeta> innerFields = buildFields(fieldType, visited);

                            if (innerFields != null && !innerFields.isEmpty())
                            {
                                fieldMeta.setInnerFieldMeta(innerFields);
                            }
                        }
                    }
                    list.add(fieldMeta);
                } catch (Exception ex)
                {
                    _logger.error(ex.getMessage(), ex);
                }
            }
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
        }

        return list;
    }

    private boolean isComplexObject(Class<?> clazz)
    {
        if (clazz == null)
        {
            return false;
        }

        Package pkg = clazz.getPackage();
        String pkgName = (pkg != null) ? pkg.getName() : "";

        return !(clazz.isPrimitive() || clazz.isEnum() || clazz.isArray() || Collection.class.isAssignableFrom(clazz) || Map.class.isAssignableFrom(clazz) || Number.class.isAssignableFrom(clazz) || CharSequence.class.isAssignableFrom(clazz) || clazz == Boolean.class || clazz == Character.class || Date.class.isAssignableFrom(clazz) || Temporal.class.isAssignableFrom(clazz) || pkgName.startsWith("java.") || pkgName.startsWith("javax.") || pkgName.startsWith("jakarta."));
    }

    /**
     * @param meta
     * @return
     */
    private String buildExampleRequest(ApiMeta meta)
    {
        try
        {
            if (meta == null || meta.getMethod() == null || meta.getRequestBody() == null || meta.getRequestBody()
                                                                                                 .isEmpty())
            {
                return meta.getExampleRequest() != null ? meta.getExampleRequest() : "{}";
            }

            String method = meta.getMethod()
                                .trim()
                                .toUpperCase();

            if (!method.equals("POST") && !method.equals("PUT") && !method.equals("PATCH") && !method.equals("DELETE"))
            {
                return meta.getExampleRequest() != null ? meta.getExampleRequest() : "{}";
            }

            return buildJsonExample(meta.getRequestBody());
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
            return "{}";
        }
    }

    /**
     * Generic JSON example generator, shared by request and response bodies alike.
     * Given a list of top-level FieldMeta (with possible nested innerFieldMeta), builds
     * a formatted example JSON string.
     */
    private String buildJsonExample(List<FieldMeta> fields)
    {
        try
        {
            if (fields == null || fields.isEmpty())
            {
                return "{}";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            for (int i = 0; i < fields.size(); i++)
            {
                FieldMeta field = fields.get(i);
                if (field == null)
                {
                    continue;
                }
                sb.append(buildField(field, 1));
                if (i < fields.size() - 1)
                {
                    sb.append(",");
                }
                sb.append("\n");
            }
            sb.append("}");
            return sb.toString();
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
            return "{}";
        }
    }

    private String buildField(FieldMeta field, int indent)
    {
        try
        {
            StringBuilder sb = new StringBuilder();

            String tab = getIndent(indent);

            sb.append(tab)
              .append("\"")
              .append(field.getName())
              .append("\": ");

            // nested object
            // nested object/list
            if (field.getInnerFieldMeta() != null && !field.getInnerFieldMeta()
                                                           .isEmpty())
            {
                List<FieldMeta> innerFields = field.getInnerFieldMeta();

                boolean isList = field.getType() != null && field.getType()
                                                                 .toLowerCase()
                                                                 .contains("list");

                // LIST
                if (isList)
                {
                    sb.append("[\n");

                    sb.append(getIndent(indent + 1))
                      .append("{\n");

                    for (int i = 0; i < innerFields.size(); i++)
                    {
                        sb.append(buildField(innerFields.get(i), indent + 2));

                        if (i < innerFields.size() - 1)
                        {
                            sb.append(",");
                        }

                        sb.append("\n");
                    }

                    sb.append(getIndent(indent + 1))
                      .append("}\n");

                    sb.append(tab)
                      .append("]");

                    return sb.toString();
                }

                // OBJECT
                sb.append("{\n");

                for (int i = 0; i < innerFields.size(); i++)
                {
                    sb.append(buildField(innerFields.get(i), indent + 1));

                    if (i < innerFields.size() - 1)
                    {
                        sb.append(",");
                    }

                    sb.append("\n");
                }

                sb.append(tab)
                  .append("}");

                return sb.toString();
            }

            String type = field.getType() == null ? "" : field.getType()
                                                              .toLowerCase();

            // example value
            if (field.getExample() != null && !field.getExample()
                                                    .toString()
                                                    .trim()
                                                    .isEmpty())
            {
                appendExampleValue(sb, field.getExample()
                                            .toString());
            }
            else
            {
                if (type.contains("string"))
                {
                    sb.append("\"sample\"");
                }
                else
                {
                    if (type.contains("int") || type.contains("long") || type.contains("double") || type.contains("float"))
                    {
                        sb.append("101");
                    }
                    else
                    {
                        if (type.contains("boolean"))
                        {
                            sb.append("true");
                        }
                        else
                        {
                            if (type.contains("list") || type.contains("array"))
                            {
                                sb.append("[]");
                            }
                            else
                            {
                                if (type.contains("map"))
                                {
                                    sb.append("{}");
                                }
                                else
                                {
                                    sb.append("\"\"");
                                }
                            }
                        }
                    }
                }
            }
            return sb.toString();
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
            return "\"Unknown\": null";
        }
    }

    private void appendExampleValue(StringBuilder sb, String example)
    {
        try
        {
            String value = example.trim();

            // already json object/array
            if (value.startsWith("{") || value.startsWith("["))
            {
                sb.append(value);
                return;
            }

            // boolean
            if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value))
            {
                sb.append(value.toLowerCase());
                return;
            }

            // number
            if (value.matches("-?\\d+(\\.\\d+)?"))
            {
                sb.append(value);
                return;
            }

            // string
            sb.append("\"")
              .append(value.replace("\"", "\\\""))
              .append("\"");
        } catch (Exception ex)
        {
            sb.append("\"\"");
        }
    }

    private String getIndent(int indent)
    {
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < indent; i++)
        {
            sb.append("  ");
        }

        return sb.toString();
    }

    private String getFirstWord(String s)
    {
        StringBuilder sb = new StringBuilder();

        for (char c : s.toCharArray())
        {
            if (Character.isUpperCase(c) && sb.length() > 0)
            {
                break;
            }

            sb.append(c);
        }

        return sb.toString();
    }

    private String getHttpMethod(Method method)
    {
        if (method.isAnnotationPresent(GetMapping.class))
        {
            return "GET";
        }
        else if (method.isAnnotationPresent(PostMapping.class))
        {
            return "POST";
        }
        else if (method.isAnnotationPresent(PutMapping.class))
        {
            return "PUT";
        }
        else if (method.isAnnotationPresent(DeleteMapping.class))
        {
            return "DELETE";
        }
        else if (method.isAnnotationPresent(PatchMapping.class))
        {
            return "PATCH";
        }
        else
        {
            return null;
        }
    }

    private String getRequestMappingPath(Class<?> controller)
    {
        String controllerPath = "";
        if (controller.isAnnotationPresent(RequestMapping.class))
        {
            RequestMapping rm = controller.getAnnotation(RequestMapping.class);
            if (rm.value().length > 0)
            {
                controllerPath = resolvePlaceholders(rm.value()[0]);
            }
        }
        return controllerPath;
    }

    private String getApiURL(Method method, String controllerPath)
    {
        String[] methodPaths = {};

        if (method.isAnnotationPresent(GetMapping.class))
        {
            methodPaths = method.getAnnotation(GetMapping.class)
                                .value();
        }
        else if (method.isAnnotationPresent(PostMapping.class))
        {
            methodPaths = method.getAnnotation(PostMapping.class)
                                .value();
        }
        else if (method.isAnnotationPresent(PutMapping.class))
        {
            methodPaths = method.getAnnotation(PutMapping.class)
                                .value();
        }
        else if (method.isAnnotationPresent(DeleteMapping.class))
        {
            methodPaths = method.getAnnotation(DeleteMapping.class)
                                .value();
        }
        else if (method.isAnnotationPresent(PatchMapping.class))
        {
            methodPaths = method.getAnnotation(PatchMapping.class)
                                .value();
        }

        if (methodPaths.length == 0)
        {
            return getContextPath() + controllerPath;
        }

        StringBuilder finalUrl = new StringBuilder();

        for (int i = 0; i < methodPaths.length; i++)
        {
            if (i > 0)
            {
                finalUrl.append(" (OR) ");
            }

            finalUrl.append(getContextPath())
                    .append(controllerPath)
                    .append(resolvePlaceholders(methodPaths[i]));
        }

        return finalUrl.toString();
    }

    public static String resolvePlaceholders(String value)
    {
        if (SpringContextHolder.getEnvironment() == null)
        {
            return value;
        }

        return SpringContextHolder.getEnvironment()
                                  .resolvePlaceholders(value);
    }

    public static String getContextPath()
    {
        if (SpringContextHolder.getEnvironment() == null)
        {
            return "";
        }
        return SpringContextHolder.getEnvironment()
                                  .getProperty("server.servlet.context-path", "");
    }

    private List<Method> getAllMethods(Class<?> clazz)
    {
        List<Method> methods = new ArrayList<>();

        while (clazz != null && clazz != Object.class)
        {
            methods.addAll(Arrays.asList(clazz.getDeclaredMethods()));
            clazz = clazz.getSuperclass();
        }

        return methods;
    }

}