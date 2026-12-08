/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.fw;

import code.document.annotation.ContentType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
public class ApiMeta implements Serializable
{
    private String groupName;

    private String reqCode;

    private String name;

    private String method;

    private String url;

    private String description;

    private List<FieldMeta> headers;

    private List<FieldMeta> queryParams;

    private List<FieldMeta> pathVariables;

    private List<FieldMeta> requestBody;

    private List<FieldMeta> filterInfos;

    private List<FieldMeta> formParams;

    private List<String> supportedFilters;

    private String additionalInfo;

    private String exampleRequest;

    /**
     * Response
     *
     * @param ReqCode
     * @param Name
     * @param Method
     */
    private List<FieldMeta> responseBody;

    private List<ResponseCodeMeta> responseCodes;

    private String exampleResponse;

    private ContentType contentType;

    public ApiMeta(String ReqCode, String Name, String Method)
    {
        this.reqCode = ReqCode;
        this.name = Name;
        this.method = Method;
        this.groupName = "APIs";
    }

    public ApiMeta()
    {
    }

    public ApiMeta name(String Name)
    {
        this.name = Name;
        return this;
    }

    public ApiMeta reqCode(String reqcode)
    {
        this.reqCode = reqcode;
        return this;
    }

    public ApiMeta description(String description)
    {
        this.description = description;
        return this;
    }

    public ApiMeta method(String method)
    {
        this.method = method;
        return this;
    }

    public ApiMeta url(String url)
    {
        this.url = url;
        return this;
    }

    public ApiMeta addFilterInfo(FieldMeta fieldMeta)
    {
        if (filterInfos == null)
        {
            filterInfos = new ArrayList<>();
        }
        filterInfos.add(fieldMeta);
        return this;
    }

    public ApiMeta addRequestBody(FieldMeta fieldMeta)
    {
        if (requestBody == null)
        {
            requestBody = new ArrayList<>();
        }
        requestBody.add(fieldMeta);
        return this;
    }

    public ApiMeta addHeader(FieldMeta fieldMeta)
    {
        if (headers == null)
        {
            headers = new ArrayList<>();
        }
        headers.add(fieldMeta);
        return this;
    }

    public ApiMeta addQueryParam(FieldMeta fieldMeta)
    {
        if (queryParams == null)
        {
            queryParams = new ArrayList<>();
        }
        queryParams.add(fieldMeta);
        return this;
    }

    public ApiMeta addPathVariables(FieldMeta fieldMeta)
    {
        if (pathVariables == null)
        {
            pathVariables = new ArrayList<>();
        }
        pathVariables.add(fieldMeta);
        return this;
    }

    public ApiMeta addFilterInfo(String name, String type, Boolean required, String description)
    {
        if (filterInfos == null)
        {
            filterInfos = new ArrayList<>();
        }
        filterInfos.add(new FieldMeta(name, type, required, description));
        return this;
    }

    public ApiMeta addRequestBody(String name, String type, Boolean required, String description)
    {
        if (requestBody == null)
        {
            requestBody = new ArrayList<>();
        }
        requestBody.add(new FieldMeta(name, type, required, description));
        return this;
    }

    public ApiMeta addHeader(String name, String type, Boolean required, String description)
    {
        if (headers == null)
        {
            headers = new ArrayList<>();
        }
        headers.add(new FieldMeta(name, type, required, description));
        return this;
    }

    public ApiMeta addQueryParam(String name, String type, Boolean required, String description)
    {
        if (queryParams == null)
        {
            queryParams = new ArrayList<>();
        }
        queryParams.add(new FieldMeta(name, type, required, description));
        return this;
    }

    public ApiMeta addPathVariables(String name, String type, Boolean required, String description)
    {
        if (pathVariables == null)
        {
            pathVariables = new ArrayList<>();
        }
        pathVariables.add(new FieldMeta(name, type, required, description));
        return this;
    }

    public String getName()
    {
        return name;
    }

    public void setName(String Name)
    {
        this.name = Name;
    }

    public String getMethod()
    {
        return method;
    }

    public void setMethod(String Method)
    {
        this.method = Method;
    }

    public String getUrl()
    {
        return url;
    }

    public void setUrl(String Url)
    {
        this.url = Url;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String Description)
    {
        this.description = Description;
    }

    public List<FieldMeta> getHeaders()
    {
        return headers;
    }

    public void setHeaders(List<FieldMeta> Headers)
    {
        if (Headers == null || Headers.isEmpty())
        {
            return;
        }
        if (this.headers == null)
        {
            this.headers = Headers;
        }
        else
        {
            this.headers.addAll(Headers);
        }
    }

    public List<FieldMeta> getQueryParams()
    {
        return queryParams;
    }

    public void setQueryParams(List<FieldMeta> QueryParams)
    {
        if (QueryParams == null || QueryParams.isEmpty())
        {
            return;
        }
        if (this.queryParams == null)
        {
            this.queryParams = QueryParams;
        }
        else
        {
            this.queryParams.addAll(QueryParams);
        }
    }

    public List<FieldMeta> getPathVariables()
    {
        return pathVariables;
    }

    public void setPathVariables(List<FieldMeta> PathVariables)
    {
        this.pathVariables = PathVariables;
    }

    public List<FieldMeta> getRequestBody()
    {
        return requestBody;
    }

    public void setRequestBody(List<FieldMeta> RequestBody)
    {
        this.requestBody = RequestBody;
    }

    public String getExampleRequest()
    {
        return exampleRequest;
    }

    public ApiMeta exampleRequest(String exampleRequest)
    {
        this.exampleRequest = exampleRequest;
        return this;
    }

    public void setExampleRequest(String ExampleRequest)
    {
        this.exampleRequest = ExampleRequest;
    }

    public List<FieldMeta> getFilterInfos()
    {
        return filterInfos;
    }

    public void setFilterInfos(List<FieldMeta> FilterInfos)
    {
        this.filterInfos = FilterInfos;
    }

    public List<String> getSupportedFilters()
    {
        return supportedFilters;
    }

    public void setSupportedFilters(List<String> SupportedFilters)
    {
        this.supportedFilters = SupportedFilters;
    }

    public String getAdditionalInfo()
    {
        return additionalInfo;
    }

    public void setAdditionalInfo(String AdditionalInfo)
    {
        this.additionalInfo = AdditionalInfo;
    }

    public String getReqCode()
    {
        return reqCode;
    }

    public void setReqCode(String ReqCode)
    {
        this.reqCode = ReqCode;
    }

    public String getGroupName()
    {
        return groupName;
    }

    public void setGroupName(String groupName)
    {
        this.groupName = groupName;
    }


    public List<FieldMeta> getResponseBody()
    {
        return responseBody;
    }

    public void setResponseBody(List<FieldMeta> ResponseBody)
    {
        this.responseBody = ResponseBody;
    }

    public List<ResponseCodeMeta> getResponseCodes()
    {
        return responseCodes;
    }

    public void setResponseCodes(List<ResponseCodeMeta> ResponseCodes)
    {
        this.responseCodes = ResponseCodes;
    }

    public String getExampleResponse()
    {
        return exampleResponse;
    }

    public void setExampleResponse(String ExampleResponse)
    {
        this.exampleResponse = ExampleResponse;
    }

    public List<FieldMeta> getFormParams()
    {
        return formParams;
    }

    public void setFormParams(List<FieldMeta> formParams)
    {
        this.formParams = formParams;
    }

    public ContentType getContentType()
    {
        return contentType;
    }

    public void setContentType(ContentType contentType)
    {
        this.contentType = contentType;
    }
}
