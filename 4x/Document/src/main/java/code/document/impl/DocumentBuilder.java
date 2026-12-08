/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.impl;

import code.document.SpringContextHolder;
import code.document.fw.ApiMeta;
import code.document.fw.DtoMeta;
import code.document.fw.EntityMeta;
import code.document.fw.EnumMeta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Prakasha.prusty
 * 25-May-2026
 */
public class DocumentBuilder
{
    private static final Logger log = LoggerFactory.getLogger(DocumentBuilder.class);

    private static DocumentBuilder INSTANCE;

    private List<ApiMeta> _apiMetaList = new ArrayList<>();

    private List<EntityMeta> _entityMetas = new ArrayList<>();

    private List<DtoMeta> _dtoMetas = new ArrayList<>();

    private List<EnumMeta> _enumMetas = new ArrayList<>();

    private boolean builded = false;

    public DocumentResource documentResource;

    private DocumentBuilder()
    {
        if (INSTANCE != null)
        {
            throw new RuntimeException("Use getInstance() method to get the single instance of this class.");
        }

    }

    public static DocumentBuilder getInstance()
    {
        if (INSTANCE == null)
        {
            synchronized (DocumentBuilder.class)
            {
                if (INSTANCE == null)
                {
                    INSTANCE = new DocumentBuilder();
                }
            }
        }
        return INSTANCE;
    }

    public void build(DocumentResource documentResource)
    {
        log.info("DOC Build method called.....");
        if (documentResource == null)
        {
            throw new IllegalArgumentException("DocumentResource cannot be null.");
        }
        if (builded)
        {
            throw new RuntimeException("build function already called.");
        }
        Environment env = SpringContextHolder.getEnvironment();
        if (null == env)
        {
            log.info("Spring Application Context is not initialized for documentation. Please ensure that SpringContextHolder is properly configured.");
            return;
        }
        if (env.getProperty("api.document.enabled") != null && !env.getProperty("api.document.enabled")
                                                                   .equalsIgnoreCase("true"))
        {
            log.info("API documentation generation is disabled via configuration. Skipping build process.");
            return;
        }

        this.documentResource = documentResource;

        if (documentResource.getControllers() != null && !documentResource.getControllers()
                                                                          .isEmpty())
        {
            _apiMetaList = DocBuilderHelper.buildApiMetaList(documentResource.getControllers());
        }
        if (documentResource.getEntityPkgs() != null && !documentResource.getEntityPkgs()
                                                                         .isEmpty())
        {
            for (String pkg : documentResource.getEntityPkgs())
            {
                try
                {
                    _entityMetas.addAll(DocBuilderHelper.buildEntitiesMetaList(pkg.trim()));
                } catch (Exception ex)
                {
                    log.error(ex.getMessage(), ex);
                }
            }
        }
        if (documentResource.getDtoPkgs() != null && !documentResource.getDtoPkgs()
                                                                      .isEmpty())
        {
            for (String pkg : documentResource.getDtoPkgs())
            {
                try
                {
                    _dtoMetas.addAll(DocBuilderHelper.buildDTOsMetaList(pkg.trim()));
                } catch (Exception ex)
                {
                    log.error(ex.getMessage(), ex);
                }
            }
        }
        if (documentResource.getEntityClasses() != null && !documentResource.getEntityClasses()
                                                                            .isEmpty())
        {
            try
            {
                _entityMetas.addAll(DocBuilderHelper.buildEntitiesMetaList(documentResource.getEntityClasses()));
            } catch (Exception ex)
            {
                log.error(ex.getMessage(), ex);
            }

        }
        if (documentResource.getDtoClasses() != null && !documentResource.getDtoClasses()
                                                                         .isEmpty())
        {
            try
            {
                _dtoMetas.addAll(DocBuilderHelper.buildDTOsMetaList(documentResource.getDtoClasses()));
            } catch (Exception ex)
            {
                log.error(ex.getMessage(), ex);
            }
        }
        if (documentResource.getEnumClasses() != null && !documentResource.getEnumClasses()
                                                                          .isEmpty())
        {
            try
            {
                _enumMetas.addAll(DocBuilderHelper.buildEnumMetaList(documentResource.getEnumClasses()));
            } catch (Exception ex)
            {
                log.error(ex.getMessage(), ex);
            }
        }
        builded = true;
        log.info("DOC Build method completed.....");
        logDocumentationUrl();
    }

    private void logDocumentationUrl()
    {
        try
        {

            String deployedIp = System.getenv("DEPLOYED_IP");

            if (deployedIp == null || deployedIp.isBlank())
            {
                deployedIp = "localhost";
            }

            String port = SpringContextHolder.getEnvironment()
                                             .getProperty("server.port", "8080");
            String contextPath = SpringContextHolder.getEnvironment()
                                                    .getProperty("server.servlet.context-path", "");

            if (!contextPath.startsWith("/") && !contextPath.isEmpty())
            {
                contextPath = "/" + contextPath;
            }

            String documentationUrl = "https://" + deployedIp + ":" + port + contextPath + "/docs";

            log.info("Documentation URL : {}", documentationUrl);

        } catch (Exception ex)
        {
            log.error("Error while logging documentation URL: {}", ex.getMessage(), ex);
        }
    }

    public List<ApiMeta> getApiMetaList()
    {
        return _apiMetaList;
    }

    public List<EntityMeta> getEntityMetas()
    {
        return _entityMetas;
    }

    public List<DtoMeta> getDtoMetas()
    {
        return _dtoMetas;
    }

    public List<EnumMeta> getEnumMetas()
    {
        return _enumMetas;
    }
}
