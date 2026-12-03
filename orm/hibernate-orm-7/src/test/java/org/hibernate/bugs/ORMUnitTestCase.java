package org.hibernate.bugs;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.testing.orm.junit.DomainModel;
import org.hibernate.testing.orm.junit.ServiceRegistry;
import org.hibernate.testing.orm.junit.SessionFactory;
import org.hibernate.testing.orm.junit.SessionFactoryScope;
import org.hibernate.testing.orm.junit.Setting;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With property access, a collection setter that iterates the passed collection causes a
 * join-fetched collection to contain only the element of the first result row.
 * Passes with 7.2.x, fails since 7.3.0.CR1 (HHH-19919).
 */
@DomainModel(
        annotatedClasses = {
                ORMUnitTestCase.Parent.class,
                ORMUnitTestCase.Child.class
        }
)
@ServiceRegistry(
        settings = {
                @Setting(name = AvailableSettings.SHOW_SQL, value = "true"),
                @Setting(name = AvailableSettings.FORMAT_SQL, value = "true"),
        }
)
@SessionFactory
class ORMUnitTestCase {

    @Test
    void hhh123Test(SessionFactoryScope scope) {
        scope.inTransaction(session -> {
            final Parent parent = new Parent(1L);
            session.persist(parent);
            for (long i = 1; i <= 3; i++) {
                final Child child = new Child(i);
                child.setParent(parent);
                session.persist(child);
            }
        });

        scope.inTransaction(session -> {
            final Parent parent = session.createSelectionQuery(
                            "select p from Parent p join fetch p.children where p.id = 1", Parent.class)
                    .getSingleResult();
            // fails with 7.3+: Expected size: 3 but was: 1
            assertThat(parent.getChildren()).hasSize(3);
        });
    }

    @Entity(name = "Parent")
    public static class Parent {

        private Long id;
        private Set<Child> children = new HashSet<>();

        public Parent() {
        }

        Parent(Long id) {
            this.id = id;
        }

        @Id
        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        @OneToMany(mappedBy = "parent")
        public Set<Child> getChildren() {
            return children;
        }

        public void setChildren(Set<Child> children) {
            this.children = children;
            // iterating the collection here (e.g. to sync the inverse side) triggers the bug
            children.forEach(child -> child.setParent(this));
        }
    }

    @Entity(name = "Child")
    public static class Child {

        private Long id;
        private Parent parent;

        public Child() {
        }

        Child(Long id) {
            this.id = id;
        }

        @Id
        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        @ManyToOne
        public Parent getParent() {
            return parent;
        }

        public void setParent(Parent parent) {
            this.parent = parent;
        }
    }
}
