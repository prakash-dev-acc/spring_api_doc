/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.fw;

import java.io.Serializable;
import java.util.List;

/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
/**
 * Meta class representing an Enum definition with inner EnumValue class
 */
public class EnumMeta implements Serializable
{
    private String name;
    private String description;
    private List<EnumValue> values;

    public EnumMeta()
    {
    }

    public EnumMeta(String name, String description, List<EnumValue> values)
    {
        this.name = name;
        this.description = description;
        this.values = values;
    }

    // Getters and Setters
    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public List<EnumValue> getValues()
    {
        return values;
    }

    public void setValues(List<EnumValue> values)
    {
        this.values = values;
    }

    /**
     * Inner class representing an Enum value/constant
     */
    public static class EnumValue implements Serializable
    {
        // Display name (e.g., "Ready")
        private String name;
        // Actual enum value (e.g., "Ready")
        private String value;
        // Description of what this value means
        private String description;

        public EnumValue()
        {
        }

        public EnumValue(String name, String value, String description)
        {
            this.name = name;
            this.value = value;
            this.description = description;
        }

        // Getters and Setters
        public String getName()
        {
            return name;
        }

        public void setName(String name)
        {
            this.name = name;
        }

        public String getValue()
        {
            return value;
        }

        public void setValue(String value)
        {
            this.value = value;
        }

        public String getDescription()
        {
            return description;
        }

        public void setDescription(String description)
        {
            this.description = description;
        }
    }
}
