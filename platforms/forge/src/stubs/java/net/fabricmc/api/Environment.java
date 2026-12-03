package net.fabricmc.api;

import java.lang.annotation.*;

/** Compile-time stand-in for Fabric Loader's @Environment; not shipped (CLASS retention). */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR, ElementType.PACKAGE})
public @interface Environment {
	EnvType value();
}
