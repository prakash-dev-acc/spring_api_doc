package code.document.impl;

import code.document.fw.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.*;

public class DocumentResource
{
    private static final Logger log = LoggerFactory.getLogger(DocumentResource.class);
    private static DocumentResource documentResource;
    private String themeColour = ThemeColor.BLUE.toCssValue();
    /*store*/
    private LinkedHashMap<Class, String> _controllers = new LinkedHashMap<>();
    private List<String> entityPkgs = new ArrayList<>();
    private List<String> dtoPkgs = new ArrayList<>();
    private List<Class> entityClasses = new ArrayList<>();
    private List<Class> dtoClasses = new ArrayList<>();
    private List<Class<? extends Enum<?>>> enumClasses = new ArrayList<>();
    //GroupName and List of QueryParams
    private Map<String, List<FieldMeta>> commonQueryParamGroup = new HashMap<>();
    private Map<String, List<FieldMeta>> commonHeadersGroup = new HashMap<>();
    private Map<Integer, ResponseModel> defaultResponseModel = new HashMap<>();

    private final LinkedHashMap<String, String> releaseNotes = new LinkedHashMap<>();

//    private InputStream releaseNoteInputStream;

//    private String releaseLog;

    private String appName = "API";

    private String appVersion = "1.0.0";

    private String logFileDir;

    private DocumentResource()
    {

    }

    public static DocumentResource getInstance()
    {
        if (documentResource == null)
        {
            documentResource = new DocumentResource();
        }
        return documentResource;
    }

    public DocumentResource appName(String appName)
    {
        this.appName = appName;
        return this;
    }

    public DocumentResource appVersion(String appVersion)
    {
        this.appVersion = appVersion;
        return this;
    }

    public DocumentResource logFileDir(String logFileDir)
    {
        this.logFileDir = logFileDir;
        return this;
    }

    /**
     * Registers a named release-notes file. Call this once per file.
     * The name becomes the sidebar label, e.g. "Core API", "Admin Module".
     */
    public DocumentResource addReleaseNote(String name, InputStream inputStream)
    {
        if (name == null || name.isBlank())
        {
            throw new IllegalArgumentException("Release note name cannot be null/blank");
        }
        if (inputStream == null)
        {
            log.warn("Release note input stream is null for '{}'", name);
            return this;
        }
        try
        {
            String content = new String(inputStream.readAllBytes());
            this.releaseNotes.put(name, content);
        } catch (Exception e)
        {
            log.error("Error while reading release note '{}': {}", name, e.getMessage(), e);
        }
        return this;
    }

    public Map<String, String> getReleaseNotes()
    {
        return releaseNotes;
    }

//    public DocumentResource releaseNoteInputStream(InputStream releaseNoteInputStream)
//    {
//        this.releaseNoteInputStream = releaseNoteInputStream;
//        if (releaseNoteInputStream != null)
//        {
//            try
//            {
//                this.releaseLog = new String(releaseNoteInputStream.readAllBytes());
//            } catch (Exception e)
//            {
//                log.error("Error while reading release note input stream: {}", e.getMessage(), e);
//            }
//        }
//        return this;
//    }

    public DocumentResource controllers(LinkedHashMap<Class, String> controllers)
    {
        this._controllers.putAll(controllers);
        return this;
    }

    public DocumentResource entityPackages(List<String> enPkgs)
    {
        this.entityPkgs.addAll(enPkgs);
        return this;
    }

    public DocumentResource dtoPackages(List<String> dtoPkgs)
    {
        this.dtoPkgs.addAll(dtoPkgs);
        return this;
    }

    public DocumentResource entityClasses(List<Class> enClzs)
    {
        this.entityClasses.addAll(enClzs);
        return this;
    }

    public DocumentResource dtoClasses(List<Class> dtoClzs)
    {
        this.dtoClasses.addAll(dtoClzs);
        return this;
    }

    public DocumentResource enumClasses(List<Class<? extends Enum<?>>> enumClazs)
    {
        this.enumClasses.addAll(enumClazs);
        return this;
    }

    public DocumentResource addCommonQueryParam(String queryParamsGroupName, List<QueryParam> queryParams)
    {
        if (queryParamsGroupName == null || queryParamsGroupName.isBlank())
        {
            throw new IllegalArgumentException("Common QueryParam group name cannot be null");
        }
        List<FieldMeta> fieldMetas = new ArrayList<>();
        for (QueryParam queryParam : queryParams)
        {
            fieldMetas.add(new FieldMeta(queryParam.queryParamName(), queryParam.dataType(), queryParam.isRequired(), queryParam.description()));
        }
        this.commonQueryParamGroup.put(queryParamsGroupName.toLowerCase(), fieldMetas);
        return this;
    }

    List<FieldMeta> getCommonpQueryParams(String queryParamsGroupName)
    {
        return this.commonQueryParamGroup.get(queryParamsGroupName.toLowerCase());
    }

    public DocumentResource addCommonHeaders(String groupName, List<Header> headers)
    {
        if (groupName == null || groupName.isBlank())
        {
            throw new IllegalArgumentException("Common QueryParam group name cannot be null");
        }
        List<FieldMeta> fieldMetas = new ArrayList<>();
        for (Header header : headers)
        {
            fieldMetas.add(new FieldMeta(header.queryParamName(), header.dataType(), header.isRequired(), header.description()));
        }
        this.commonHeadersGroup.put(groupName.toLowerCase(), fieldMetas);
        return this;
    }

    public DocumentResource themeColor(ThemeColor theme)
    {
        if (theme == null)
        {
            return this;
        }
        this.themeColour = theme.toCssValue();
        return this;
    }

    public DocumentResource defaultResponses(List<ResponseModel> responseModels)
    {
        if (responseModels == null || responseModels.isEmpty())
        {
            return this;
        }
        for (ResponseModel model : responseModels)
        {
            defaultResponseModel.put(model.getCode(), model);
        }
        return this;
    }

    public ResponseModel getResponceModelForCode(Integer code)
    {
        if (code == null)
        {
            return null;
        }
        return defaultResponseModel.get(code);
    }

    public String getThemeColour()
    {
        return themeColour;
    }

    List<FieldMeta> getCommonHeader(String headerGroupName)
    {
        return this.commonHeadersGroup.get(headerGroupName.toLowerCase());
    }

    public String getLogFileDir()
    {
        return logFileDir;
    }

    public LinkedHashMap<Class, String> getControllers()
    {
        return _controllers;
    }

    public List<String> getEntityPkgs()
    {
        return entityPkgs;
    }

    public List<String> getDtoPkgs()
    {
        return dtoPkgs;
    }

    public List<Class> getEntityClasses()
    {
        return entityClasses;
    }

    public List<Class> getDtoClasses()
    {
        return dtoClasses;
    }

    public List<Class<? extends Enum<?>>> getEnumClasses()
    {
        return enumClasses;
    }

//    public InputStream getReleaseNoteInputStream()
//    {
//        return releaseNoteInputStream;
//    }

    public String getAppName()
    {
        return appName;
    }

    public String getAppVersion()
    {
        return appVersion;
    }

//    public Optional<String> getReleaseLog()
//    {
//        return Optional.ofNullable(releaseLog);
//    }
}
