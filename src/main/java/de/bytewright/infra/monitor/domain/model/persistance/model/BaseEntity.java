package de.bytewright.infra.monitor.domain.model.persistance.model;

import jakarta.annotation.Nonnull;
import org.hibernate.proxy.HibernateProxy;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

abstract class BaseEntity {
 // protected static final String UUID_GENERATION = "UUID default gen_random_uuid()"; // POSTGRES
  protected static final String UUID_GENERATION = "UUID default random_uuid()"; // H2 DB
  protected static final String TEXT_COL = "TEXT";

  public abstract UUID getId();

  protected Object[] getFieldsForEquals() {
    return List.of(Objects.requireNonNull(getId())).toArray();
  }

  @Override
  public final boolean equals(Object o) {
    if (this == o) return true;
    if (o == null) return false;
    Class<?> oEffectiveClass = getClassWithoutProxy(o);
    Class<?> thisEffectiveClass = getClassWithoutProxy(this);
    if (thisEffectiveClass != oEffectiveClass) return false;
    return isEqualEntity(o);
  }

  protected boolean isEqualEntity(@Nonnull Object that) {
    if (that instanceof BaseEntity entity) {
      if (this.getId() == null || entity.getId() == null) {
        return false;
      }
      return Arrays.equals(getFieldsForEquals(), entity.getFieldsForEquals());
    }
    return false;
  }

  @Override
  public final int hashCode() {
    return Objects.hash(getClassWithoutProxy(this).hashCode(), getId());
  }

  private static Class<?> getClassWithoutProxy(Object o) {
    if (o instanceof HibernateProxy hibernateProxy) {
      return hibernateProxy.getHibernateLazyInitializer().getPersistentClass();
    }
    return o.getClass();
  }
}
