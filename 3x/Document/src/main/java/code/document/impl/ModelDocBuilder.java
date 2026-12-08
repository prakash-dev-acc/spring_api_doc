package code.document.impl;

import code.document.annotation.Doc;
import code.document.fw.DtoMeta;
import code.document.fw.EntityMeta;
import code.document.fw.EnumMeta;
import code.document.fw.FieldMeta;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class ModelDocBuilder
{
    public List<EntityMeta> createEntityMetaList(List<Class> clz)
    {
        try
        {
            return loadEntityMeta(clz);
        } catch (Exception e)
        {
            return null;
        }
    }

    public List<EnumMeta> createEnumMetaList(List<Class<? extends Enum<?>>> clzs)
    {
        List<EnumMeta> enumMetas = new ArrayList<>();
        for (Class<? extends Enum<?>> clz : clzs)
        {
            enumMetas.add(buildEnumMeta(clz));
        }
        return enumMetas;
    }

    public List<DtoMeta> createDtoMetaList(List<Class> clzs)
    {
        List<DtoMeta> dtoMetas = new ArrayList<>();
        for (Class<?> clz : clzs)
        {
            try
            {
                DtoMeta dtoMeta = buildDtoMeta(clz);
                if (dtoMeta != null)
                {
                    dtoMetas.add(dtoMeta);
                }
            } catch (Exception e)
            {
            }
        }
        return dtoMetas;
    }

    private List<EntityMeta> loadEntityMeta(List<Class> classes) throws Exception
    {
        List<EntityMeta> metaList = new ArrayList<>();
        for (Class<?> clazz : classes)
        {
            if (!clazz.isAnnotationPresent(Doc.class))
            {
                continue;
            }

            Doc schema = clazz.getAnnotation(Doc.class);
            //build EntityMeta
            EntityMeta entityMeta = new EntityMeta();
            entityMeta.setName((schema.name() == null || schema.name()
                                                               .isBlank()) ? clazz.getSimpleName() : schema.name());
            entityMeta.setGroupName(resolveGroupName(clazz));
            entityMeta.setDescription(schema.description());

            //build FieldMeta
            List<FieldMeta> fieldMetas = new ArrayList<>();

            for (Field field : clazz.getDeclaredFields())
            {
                FieldMeta fieldMeta = buildFieldMeta(field);

                if (fieldMeta != null)
                {
                    fieldMetas.add(fieldMeta);
                }
            }

            entityMeta.setFields(fieldMetas);

            metaList.add(entityMeta);
        }

        return metaList;
    }

    private FieldMeta buildFieldMeta(Field field)
    {
        if (!field.isAnnotationPresent(Doc.class))
        {
            return null;
        }

        Doc attrDoc = field.getAnnotation(Doc.class);

        String fieldName = field.getName();
        String type = field.getType()
                           .getSimpleName();

        FieldMeta fieldMeta = new FieldMeta(fieldName, type, !attrDoc.nullable(), DocBuilderHelper.buildDescrription(attrDoc));
        fieldMeta.setSize(DocBuilderHelper.getResolvedSize(attrDoc));

        /*
         * Handle List<T>
         */
        if (field.getType()
                 .isEnum())
        {
            fieldMeta.setType("(Enum) " + field.getType()
                                               .getSimpleName());
//            Class<? extends Enum<?>> enumClass = (Class<? extends Enum<?>>) field.getType();
//
//            List<String> enumValues = Arrays.stream(enumClass.getEnumConstants())
//                                            .map(Enum::name)
//                                            .toList();
//
//            fieldMeta.setType("(Enum) " + field.getType()
//                                               .getSimpleName() + "[" + String.join(", ", enumValues) + "]");
        }
        else if (List.class.isAssignableFrom(field.getType()))
        {
            Type genericType = field.getGenericType();

            if (genericType instanceof ParameterizedType parameterizedType)
            {
                Type[] actualTypes = parameterizedType.getActualTypeArguments();

                if (actualTypes.length > 0)
                {
                    Type actualType = actualTypes[0];

                    if (actualType instanceof Class<?> innerClass)
                    {
                        if (isPrimitiveOrWrapper(innerClass))
                        {
                            fieldMeta.setType("List<" + innerClass.getSimpleName() + ">");
                        }
                        else if (innerClass.isEnum())
                        {
                            Class<? extends Enum<?>> enumClass = (Class<? extends Enum<?>>) innerClass;
                            List<String> enumValues = Arrays.stream(enumClass.getEnumConstants())
                                                            .map(Enum::name)
                                                            .toList();
                            fieldMeta.setType("List<" + innerClass.getSimpleName() + "[" + String.join(", ", enumValues) + "]" + ">");
                        }
                        else
                        {
                            List<FieldMeta> innerFields = extractInnerFields(innerClass);

                            fieldMeta.setInnerFieldMeta(innerFields);
                        }
                    }
                }
            }
        }
        else if (!isPrimitiveOrWrapper(field.getType()))
        {
            /*
             * Handle Inner Object
             */
            List<FieldMeta> innerFields = extractInnerFields(field.getType());

            fieldMeta.setInnerFieldMeta(innerFields);
        }

        return fieldMeta;
    }

    private List<FieldMeta> extractInnerFields(Class<?> clazz)
    {
        List<FieldMeta> innerFields = new ArrayList<>();

        for (Field innerField : clazz.getDeclaredFields())
        {
            FieldMeta innerMeta = buildFieldMeta(innerField);

            if (innerMeta != null)
            {
                innerFields.add(innerMeta);
            }
        }

        return innerFields;
    }

    private boolean isPrimitiveOrWrapper(Class<?> clazz)
    {
        return clazz.isPrimitive() || clazz == String.class || clazz == Integer.class || clazz == Long.class || clazz == Double.class || clazz == Float.class || clazz == Boolean.class || clazz == Short.class || clazz == Byte.class || clazz == Character.class;
    }


    /*Build ENUM DOC */
    private EnumMeta buildEnumMeta(Class<? extends Enum<?>> enumClass)
    {
        String enumName = enumClass.getSimpleName();

        // Get all enum constants
        Enum<?>[] enumConstants = enumClass.getEnumConstants();
        List<EnumMeta.EnumValue> values = new ArrayList<>();

        for (Enum<?> enumConstant : enumConstants)
        {
            String valueName = enumConstant.name();
            String valueDisplay = enumConstant.name(); // Using name() as value

            // Default description - can be customized per enum
            String valueDescription = getEnumDefaultDescription(enumClass, enumConstant);

            EnumMeta.EnumValue enumValue = new EnumMeta.EnumValue(valueName, // name (e.g., "READY")
                    valueDisplay, // value (e.g., "READY") 
                    valueDescription);

            values.add(enumValue);
        }

        return new EnumMeta(enumName, getEnumTypeDescription(enumClass), values);
    }

    private String getEnumTypeDescription(Class<? extends Enum<?>> enumClass)
    {
        // Generate description based on enum name
        String enumName = enumClass.getSimpleName();

        // Convert camelCase to readable format
        String readable = enumName.replaceAll("([A-Z])", " $1")
                                  .trim()
                                  .toLowerCase();
        readable = readable.substring(0, 1)
                           .toUpperCase() + readable.substring(1);

        return readable + " values";
    }

    private String getEnumDefaultDescription(Class<? extends Enum<?>> enumClass, Enum<?> enumValue)
    {
        // Default description - can be overridden per enum type
        String valueName = enumValue.name();

        // Convert underscore format to readable format
        String readable = valueName.replace("_", " ")
                                   .toLowerCase();
        readable = readable.substring(0, 1)
                           .toUpperCase() + readable.substring(1);

        return readable;
    }

    /* -------------------------BUILD DTO META-------------------------------- */
    private DtoMeta buildDtoMeta(Class<?> dtoClass)
    {
        if (!dtoClass.isAnnotationPresent(Doc.class))
        {
            return null;
        }
        Doc classApiSchema = dtoClass.getAnnotation(Doc.class);

        // Get all declared fields
        java.lang.reflect.Field[] declaredFields = dtoClass.getDeclaredFields();
        List<FieldMeta> fields = new ArrayList<>();

        for (java.lang.reflect.Field field : declaredFields)
        {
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
            fieldMeta.setSize(DocBuilderHelper.getResolvedSize(schema));
            fieldMeta.setDescription(DocBuilderHelper.buildDescrription(schema));
            fieldMeta.setType(field.getType()
                                   .getSimpleName());

            fields.add(fieldMeta);
        }

        DtoMeta dtoMeta = new DtoMeta();
        dtoMeta.setName(dtoClass.getSimpleName());
        dtoMeta.setDescription(classApiSchema.description());
        dtoMeta.setFields(fields);

        return dtoMeta;
    }

    /**
     * Derives a simple group name from a class's package —
     * simply the last segment of the package name.
     * e.g. "code.document.sys"          -> "sys"
     * "code.document.entities.sys" -> "sys"
     * "code.document.model.admin"  -> "admin"
     */
    private String resolveGroupName(Class<?> clazz)
    {
        Package pkg = clazz.getPackage();
        String packageName = (pkg != null) ? pkg.getName() : "";

        if (packageName.isEmpty())
        {
            return "general";
        }

        String[] segments = packageName.split("\\.");
        String last = segments[segments.length - 1];

        return last.isEmpty() ? "general" : last.toLowerCase();
    }

}
