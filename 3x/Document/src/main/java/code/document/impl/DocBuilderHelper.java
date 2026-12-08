/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.impl;

import code.document.annotation.Doc;
import code.document.fw.ApiMeta;
import code.document.fw.DtoMeta;
import code.document.fw.EntityMeta;
import code.document.fw.EnumMeta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.lang.reflect.Field;
import java.net.URL;
import java.util.*;
import java.util.function.Function;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

/**
 * @author Prakasha.prusty
 * 22-May-2026
 */
class DocBuilderHelper
{
    private final static Logger _logger = LoggerFactory.getLogger(DocBuilderHelper.class);

    /**
     * Map of ApiGroupName and Controller class
     *
     * @param controller
     * @return
     */
    public static List<ApiMeta> buildApiMetaList(LinkedHashMap<Class, String> controller)
    {
        if (controller == null || controller.isEmpty())
        {
            throw new IllegalArgumentException("Controller class refister failed.");
        }
        List<ApiMeta> list = new ArrayList<>();
        ApiDocBuilder restSchemaMetaBuilder = new ApiDocBuilder();
        for (Map.Entry<Class, String> entry : controller.entrySet())
        {
            Class key = entry.getKey();
            String value = entry.getValue();
            List<ApiMeta> newList = restSchemaMetaBuilder.getApiMetaList(key, value);
            resolveDuplicateWithGroupName(newList, list);
            list.addAll(newList);
        }
        return list;
    }

    private static void resolveDuplicateWithGroupName(List<ApiMeta> newList, List<ApiMeta> exist)
    {
        if (exist == null || exist.isEmpty()) return;
        Map<String, ApiMeta> exm = exist.stream().collect(Collectors.toMap(ApiMeta::getReqCode, Function.identity()));
        for (ApiMeta apiMeta : newList)
        {
            if (exm.containsKey(apiMeta.getReqCode()))
            {
                String suffix = "";
                for (int i = 1; i < exm.size(); i++)
                {
                    suffix = "(" + i + ")";
                    if (!exm.containsKey(apiMeta.getReqCode() + suffix))
                    {
                        break;
                    }
                }
                apiMeta.setReqCode(apiMeta.getReqCode() + " " + suffix);
                apiMeta.setName(apiMeta.getName() + " " + suffix);
            }
        }
    }

    public static List<EntityMeta> buildEntitiesMetaList(String packageName) throws Exception
    {
        List<Class> classes = DocBuilderHelper.getClasses(packageName);
        List<EntityMeta> entityMetas = new ModelDocBuilder().createEntityMetaList(classes);
        return entityMetas;
    }

    public static List<EntityMeta> buildEntitiesMetaList(List<Class> classes) throws Exception
    {
        List<EntityMeta> entityMetas = new ModelDocBuilder().createEntityMetaList(classes);
        return entityMetas;
    }

    public static List<DtoMeta> buildDTOsMetaList(String packageName) throws Exception
    {
        List<Class> classes = DocBuilderHelper.getClasses(packageName);
        List<DtoMeta> dtoMetas = new ModelDocBuilder().createDtoMetaList(classes);
        return dtoMetas;
    }

    public static List<DtoMeta> buildDTOsMetaList(List<Class> classes) throws Exception
    {
        List<DtoMeta> dtoMetas = new ModelDocBuilder().createDtoMetaList(classes);
        return dtoMetas;
    }

    public static List<EnumMeta> buildEnumMetaList(List<Class<? extends Enum<?>>> clzs) throws Exception
    {
        List<EnumMeta> dtoMetas = new ModelDocBuilder().createEnumMetaList(clzs);
        return dtoMetas;
    }

    public static String getEnumValues(Class<? extends Enum> enumClass)
    {
        try
        {
            Enum[] enums = enumClass.getEnumConstants();

            if (enums == null || enums.length == 0)
            {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (Enum e : enums)
            {
                if (sb.length() > 0)
                {
                    sb.append(",");
                }
                sb.append(e.name());
            }
            return sb.toString();
        } catch (Exception ex)
        {
            _logger.error(ex.getMessage(), ex);
            return "";
        }
    }

    public static String buildDescrription(Doc doc)
    {
        StringBuilder desc = new StringBuilder();
        desc.append(doc.description()).append(".\n");
        if (doc.enumClass() != null && doc.enumClass() != Enum.class)
        {
            String enumValues = getEnumValues(doc.enumClass());
            desc.append("- Enum(").append(enumValues).append(")\n");
        }
        if (doc.pattern() != null && !doc.pattern().isBlank())
        {
            desc.append("- Pattern: \"").append(doc.pattern()).append("\" \n");
        }
        if (doc.lengthMin() > 0 || doc.lengthMax() > 0)
        {
            desc.append("- Size: ").append(getResolvedSize(doc)).append("\n");
        }

        if (doc.editable() == false)
        {
            desc.append("- Not Editable.").append("\n");
        }
        if (doc.nullable() == false)
        {
            desc.append("- Not Nullable.").append("\n");
        }
        if (doc.unique() == true)
        {
            desc.append("- Attribute Must be Unique.").append("\n");
        }
        if (doc.example() != null && !doc.example().isBlank())
        {
            desc.append("- Example: \"").append(doc.example()).append("\" \n");
        }
        if (doc.since() != null && !doc.since().isBlank())
        {
            desc.append("- Since: ").append(doc.since()).append("\n");
        }
        if (doc.comment() != null && !doc.comment().isBlank())
        {
            desc.append("- Comment: ").append(doc.comment()).append("\n");
        }
        return desc.toString();
    }

    public static String getResolvedSize(Doc schema)
    {
        StringBuilder size = new StringBuilder("");
        if (schema.lengthMin() > 0)
        {
            size.append(schema.lengthMin());
        }
        if (schema.lengthMax() > 0)
        {
            if (!size.isEmpty())
            {
                size.append(" - ");
            }
            size.append(schema.lengthMax());
        }
        if (size.isEmpty())
        {
            size.append("-");
        }

        return size.toString();
    }

    public static Field[] getAllFields(Class<?> type)
    {
        List<Field> fields = new ArrayList<>();

        Class<?> current = type;

        while (current != null && current != Object.class)
        {
            fields.addAll(Arrays.asList(current.getDeclaredFields()));

            current = current.getSuperclass();
        }

        return fields.toArray(Field[]::new);
    }

    public static List<Class> getClasses(String packageName) throws Exception
    {
        Set<String> classNames = new HashSet<>();

        List<Class> classes = new ArrayList<>();

        String path = packageName.replace('.', '/');

        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();

        Enumeration<URL> resources = classLoader.getResources(path);

        while (resources.hasMoreElements())
        {
            URL resource = resources.nextElement();

            String protocol = resource.getProtocol();

            /*
             * File system classes
             */
            if ("file".equals(protocol))
            {
                File directory = new File(resource.toURI());

                findClasses(directory, packageName, classNames);
            }
            /*
             * Jar classes
             */
            else if ("jar".equals(protocol))
            {
                java.net.JarURLConnection connection = (java.net.JarURLConnection) resource.openConnection();

                JarFile jarFile = connection.getJarFile();

                Enumeration<JarEntry> entries = jarFile.entries();

                while (entries.hasMoreElements())
                {
                    JarEntry entry = entries.nextElement();

                    String name = entry.getName();

                    if ((name.startsWith(path) || name.startsWith("BOOT-INF/classes/" + path)) && name.endsWith(".class") && !entry.isDirectory())
                    {
                        if (name.startsWith("BOOT-INF/classes/"))
                        {
                            name = name.substring("BOOT-INF/classes/".length());
                        }

                        String className = name.replace('/', '.').substring(0, name.length() - 6);

                        classNames.add(className);
                    }
                }

                jarFile.close();
            }
        }

        /*
         * Load unique classes
         */
        for (String className : classNames)
        {
            classes.add(Class.forName(className));
        }

        return classes;
    }

    private static void findClasses(File directory, String packageName, Set<String> classNames)
    {
        if (!directory.exists())
        {
            return;
        }

        File[] files = directory.listFiles();

        if (files == null)
        {
            return;
        }

        for (File file : files)
        {
            if (file.isDirectory())
            {
                findClasses(file, packageName + "." + file.getName(), classNames);
            }
            else if (file.getName().endsWith(".class"))
            {
                String className = packageName + '.' + file.getName().substring(0, file.getName().length() - 6);

                classNames.add(className);
            }
        }
    }
}
