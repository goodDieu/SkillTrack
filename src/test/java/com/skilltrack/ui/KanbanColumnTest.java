package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.DefiStatut;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

class KanbanColumnTest {
  @Test
  void canBeBuiltWithOrWithoutAScreen() {
    KanbanActions actions =
        (KanbanActions)
            Proxy.newProxyInstance(
                KanbanActions.class.getClassLoader(),
                new Class<?>[] {KanbanActions.class},
                (proxy, method, args) -> null);

    KanbanColumn column = new KanbanColumn(DefiStatut.OUVERT, "Ouvert", true, actions);

    assertThat(column.getComponentCount()).isPositive();
  }
}
