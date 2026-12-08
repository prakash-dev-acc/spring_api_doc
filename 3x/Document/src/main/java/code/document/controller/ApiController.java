package code.document.controller;

import code.document.fw.ApiMeta;
import code.document.fw.DtoMeta;
import code.document.fw.EntityMeta;
import code.document.fw.EnumMeta;
import code.document.impl.DocumentBuilder;
import code.document.impl.DocumentResource;
import code.document.impl.PdfDocumentService;
import jakarta.annotation.PostConstruct;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
@Controller
@RequestMapping("/docs")
public class ApiController
{
    private PdfDocumentService pdfService;

    @PostConstruct
    public void postConstruct()
    {
        try
        {
            pdfService = new PdfDocumentService();
            LoggerFactory.getLogger(ApiController.class)
                         .info("API DOC CONTROLLER LOADED");
        } catch (Throwable throwable)
        {
            LoggerFactory.getLogger(ApiController.class)
                         .warn("PDF can not be generate. PDFDocumentService instantiation failed", throwable);
        }

    }

    @GetMapping
    public String apiDocs(Model model)
    {
        addBaseModelAttribute(model);
        return "api-docs";
    }

    /**
     * Data Model Designer page (Entities & DTOs)
     *
     * @return
     */
    @GetMapping("/model")
    public String modelDesigner(Model model)
    {
        addBaseModelAttribute(model);
        return "model"; // Returns model.html
    }

    @GetMapping("/changelog")
    public String changeLogModal(Model model)
    {
        addBaseModelAttribute(model);
        return "changelog"; // Returns model.html
    }

    @GetMapping("/logs")
    public String logsModal(Model model)
    {
        addBaseModelAttribute(model);
        return "logs"; // Returns model.html
    }

    // THIS METHOD IS CALLED BY THE HTML PAGE
    @GetMapping("/data")
    @ResponseBody
    public ResponseEntity<List<ApiMeta>> getAllApis()
    {
        List<ApiMeta> apis = DocumentBuilder.getInstance()
                                            .getApiMetaList();
        apis.sort(Comparator.comparing(ApiMeta::getName, String.CASE_INSENSITIVE_ORDER));
        return new ResponseEntity<>(apis, HttpStatus.OK);
    }

    @GetMapping("/entities")
    @ResponseBody
    public ResponseEntity<List<EntityMeta>> getAllEntities() throws Exception
    {
        return new ResponseEntity<>(DocumentBuilder.getInstance()
                                                   .getEntityMetas(), HttpStatus.OK);

    }

    @GetMapping("/dtos")
    @ResponseBody
    public ResponseEntity<List<DtoMeta>> getAllDtos() throws Exception
    {
        return new ResponseEntity<>(DocumentBuilder.getInstance()
                                                   .getDtoMetas(), HttpStatus.OK);
    }

    @GetMapping("/enums")
    @ResponseBody
    public ResponseEntity<List<EnumMeta>> getAllEnums()
    {
        return new ResponseEntity<>(DocumentBuilder.getInstance()
                                                   .getEnumMetas(), HttpStatus.OK);
    }

    @GetMapping("/release-notes")
    public ResponseEntity<?> getReleaseNotes()
    {
        try
        {
            DocumentResource resource = DocumentBuilder.getInstance().documentResource;
            Map<String, String> notes = resource.getReleaseNotes();
            return ResponseEntity.ok(notes);
        } catch (Exception e)
        {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                 .body("Error reading release notes: " + e.getMessage());
        }
    }
//    @GetMapping("/release-notes")
//    public ResponseEntity<String> getReleaseNotes()
//    {
//        try
//        {
//
//            DocumentResource resource = DocumentBuilder.getInstance().documentResource;
//            String content = resource.getReleaseLog()
//                                     .orElse("No release notes available.");
//
//            return ResponseEntity.ok()
//                                 .contentType(MediaType.TEXT_PLAIN)
//                                 .body(content);
//
//        } catch (Exception e)
//        {
//            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//                                 .body("Error reading release notes: " + e.getMessage());
//        }
//    }

    /**
     * Get list of available log files
     *
     * @return list of log file names
     */
    @GetMapping("/logs/list")
    @ResponseBody
    public ResponseEntity<List<String>> getLogFilesList()
    {
        try
        {
            java.nio.file.Path logsPath = java.nio.file.Paths.get(DocumentBuilder.getInstance().documentResource.getLogFileDir());
            List<String> logFiles = new ArrayList<>();

            if (java.nio.file.Files.exists(logsPath))
            {
                logFiles = java.nio.file.Files.list(logsPath)
                                              .filter(java.nio.file.Files::isRegularFile)
                                              .filter(path -> isSupportedLogFile(path.getFileName()
                                                                                     .toString()))
                                              .sorted((a, b) ->
                                              {
                                                  try
                                                  {
                                                      return java.nio.file.Files.getLastModifiedTime(b)
                                                                                .compareTo(java.nio.file.Files.getLastModifiedTime(a));
                                                  } catch (java.io.IOException e)
                                                  {
                                                      return 0;
                                                  }
                                              })
                                              .map(path -> path.getFileName()
                                                               .toString())
                                              .toList();
            }

            return new ResponseEntity<>(logFiles, HttpStatus.OK);
        } catch (Exception e)
        {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                 .body(new ArrayList<>());
        }
    }

    private static boolean isSupportedLogFile(String name)
    {
        String lower = name.toLowerCase();
        return lower.endsWith(".log") || lower.endsWith(".txt") || lower.endsWith(".zip") || lower.endsWith(".gz");
    }

    /**
     * Get content of a specific log file
     *
     * @param fileName name of the log file
     * @param lines    number of lines to return (default 500)
     * @return file content
     */
    @GetMapping("/logs/file")
    public ResponseEntity<String> getLogFile(@RequestParam String fileName, @RequestParam(defaultValue = "500") int lines)
    {
        try
        {
            if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\"))
            {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                     .body("Invalid file name");
            }

            java.nio.file.Path filePath = java.nio.file.Paths.get(DocumentBuilder.getInstance().documentResource.getLogFileDir(), fileName);

            if (!java.nio.file.Files.exists(filePath))
            {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                     .body("Log file not found: " + fileName);
            }

            List<String> allLines = readLogLines(filePath, fileName);

            List<String> lastLines = (lines == 0 || allLines.size() <= lines) ? allLines : allLines.subList(allLines.size() - lines, allLines.size());

            String content = String.join("\n", lastLines);

            return ResponseEntity.ok()
                                 .contentType(MediaType.TEXT_PLAIN)
                                 .body(content);
        } catch (Exception e)
        {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                 .body("Error reading log file: " + e.getMessage());
        }
    }

    /**
     * Reads all lines from a log file, transparently handling .gz (single compressed
     * file) and .zip (archive — first .log/.txt entry found is used) formats.
     */
    private List<String> readLogLines(java.nio.file.Path filePath, String fileName) throws java.io.IOException
    {
        String lower = fileName.toLowerCase();

        if (lower.endsWith(".gz"))
        {
            try (java.util.zip.GZIPInputStream gis = new java.util.zip.GZIPInputStream(java.nio.file.Files.newInputStream(filePath)); java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(gis, StandardCharsets.UTF_8)))
            {
                return reader.lines()
                             .toList();
            }
        }

        if (lower.endsWith(".zip"))
        {
            try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(java.nio.file.Files.newInputStream(filePath)))
            {
                java.util.zip.ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null)
                {
                    if (entry.isDirectory())
                    {
                        continue;
                    }
                    String entryLower = entry.getName()
                                             .toLowerCase();
                    if (entryLower.endsWith(".log") || entryLower.endsWith(".txt"))
                    {
                        java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(zis, StandardCharsets.UTF_8));
                        return reader.lines()
                                     .toList();
                    }
                }
                return List.of("(No .log/.txt entry found inside zip: " + fileName + ")");
            }
        }

        // Plain text
        return java.nio.file.Files.readAllLines(filePath, StandardCharsets.UTF_8);
    }

    @GetMapping("/logs/download")
    public ResponseEntity<org.springframework.core.io.Resource> downloadLogFile(@RequestParam String fileName)
    {
        try
        {
            if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\"))
            {
                return ResponseEntity.badRequest()
                                     .build();
            }

            java.nio.file.Path filePath = java.nio.file.Paths.get(DocumentBuilder.getInstance().documentResource.getLogFileDir(), fileName);

            if (!java.nio.file.Files.exists(filePath))
            {
                return ResponseEntity.notFound()
                                     .build();
            }

            org.springframework.core.io.Resource resource = new org.springframework.core.io.UrlResource(filePath.toUri());

            return ResponseEntity.ok()
                                 .contentType(MediaType.APPLICATION_OCTET_STREAM)
                                 .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                                 .body(resource);
        } catch (Exception e)
        {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                 .build();
        }
    }

//    @GetMapping("/logs/file") Prakash
//    public ResponseEntity<String> getLogFile(@RequestParam String fileName, @RequestParam(defaultValue = "500") int lines)
//    {
//        try
//        {
//            // Security: prevent path traversal
//            if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\"))
//            {
//                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
//                                     .body("Invalid file name");
//            }
//
//            java.nio.file.Path filePath = java.nio.file.Paths.get(DocumentBuilder.getInstance().documentResource.getLogFileDir(), fileName);
//
//            if (!java.nio.file.Files.exists(filePath))
//            {
//                return ResponseEntity.status(HttpStatus.NOT_FOUND)
//                                     .body("Log file not found: " + fileName);
//            }
//            if (lines == 0)
//            {
//                String content = java.nio.file.Files.readString(filePath, StandardCharsets.UTF_8);
//
//                return ResponseEntity.ok()
//                                     .contentType(MediaType.TEXT_PLAIN)
//                                     .body(content);
//            }
//
//            // Read file content
//            List<String> allLines = java.nio.file.Files.readAllLines(filePath, StandardCharsets.UTF_8);
//
//            // Get last N lines
//            List<String> lastLines = allLines.size() > lines ? allLines.subList(allLines.size() - lines, allLines.size()) : allLines;
//
//            String content = String.join("\n", lastLines);
//
//            return ResponseEntity.ok()
//                                 .contentType(MediaType.TEXT_PLAIN)
//                                 .body(content);
//        } catch (Exception e)
//        {
//            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//                                 .body("Error reading log file: " + e.getMessage());
//        }
//    }


    private void addBaseModelAttribute(Model model)
    {
        DocumentResource resource = DocumentBuilder.getInstance().documentResource;
        model.addAttribute("themeColor", resource.getThemeColour());
        model.addAttribute("appName", resource.getAppName());
        model.addAttribute("appVersion", resource.getAppVersion());
    }

    /**
     * Download API documentation as PDF
     *
     * @return PDF file as byte array with appropriate headers
     */
    @GetMapping("/download/pdf")
    public ResponseEntity<byte[]> downloadDocumentationPdf()
    {
        try
        {
            if (pdfService == null)
            {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                     .body(("Unable to generating pdf file.").getBytes(StandardCharsets.UTF_8));
            }
            byte[] pdfContent = pdfService.generateApiDocumentationPdf();

            // Generate filename with timestamp
            String timestamp = LocalDateTime.now()
                                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            String filename = "API_Documentation_" + timestamp + ".pdf";

            // Set HTTP headers for file download
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", filename);
            headers.setCacheControl("no-cache, no-store, must-revalidate");
            headers.setPragma("no-cache");

            return new ResponseEntity<>(pdfContent, headers, HttpStatus.OK);
        } catch (IOException e)
        {
            LoggerFactory.getLogger(ApiController.class)
                         .error("Unexpected error while generating PDF documentation", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                 .body(("Error generating PDF: " + e.getMessage()).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e)
        {
            LoggerFactory.getLogger(ApiController.class)
                         .error("Unexpected error while generating PDF documentation", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                 .body(("Unexpected error: " + e.getMessage()).getBytes(StandardCharsets.UTF_8));
        }
    }
}
