/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package code.document.fw;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Prakasha.prusty/prakash.dev.acc@gmail.com
 * 02-Mar-2026
 */
public class FieldMeta implements Serializable
{

    private String name;

    private String type;

    private Boolean required;

    private String description;

    private List<FieldMeta> innerFieldMeta;

    private String size;

    private Object example;

    public FieldMeta(String name, String type, Boolean required, String description)
    {
        this.name = name;
        this.type = type;
        this.required = required;
        this.description = description;
    }

    public FieldMeta()
    {

    }

    public String getName()
    {
        return name;
    }

    public void setName(String Name)
    {
        this.name = Name;
    }

    public String getType()
    {
        return type;
    }

    public void setType(String Type)
    {
        this.type = Type;
    }

    public Boolean getRequired()
    {
        return required;
    }

    public void setRequired(Boolean Required)
    {
        this.required = Required;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String Description)
    {
        this.description = Description;
    }

    public List<FieldMeta> getInnerFieldMeta()
    {
        return innerFieldMeta;
    }

    public void setInnerFieldMeta(List<FieldMeta> InnerFieldMeta)
    {
        this.innerFieldMeta = InnerFieldMeta;
    }

    public FieldMeta addInnerFieldMeta(FieldMeta filedmeta)
    {
        if (this.innerFieldMeta == null)
        {
            this.innerFieldMeta = new ArrayList<>();
        }
        this.innerFieldMeta.add(filedmeta);
        return this;
    }

    public FieldMeta addInnerFieldMeta(String name, String type, Boolean required, String description)
    {
        if (this.innerFieldMeta == null)
        {
            this.innerFieldMeta = new ArrayList<>();
        }
        this.innerFieldMeta.add(new FieldMeta(name, type, required, description));
        return this;
    }

    public String getSize()
    {
        return size;
    }

    public void setSize(String Size)
    {
        this.size = Size;
    }

    public Object getExample()
    {
        return example;
    }

    public void setExample(Object example)
    {
        this.example = example;
    }
}
