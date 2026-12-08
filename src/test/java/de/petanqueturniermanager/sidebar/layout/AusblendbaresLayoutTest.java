/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.sidebar.layout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.sun.star.awt.Rectangle;
import com.sun.star.awt.XControl;
import com.sun.star.awt.XWindow;

class AusblendbaresLayoutTest {

	@Test
	void ausgeblendetBelegtKeineHoeheUndVerstecktAlleControls() {
		XControl symbol = fenster();
		XControl text = fenster();
		Layout inneres = mock(Layout.class);
		var layout = new AusblendbaresLayout(inneres, List.of(symbol, text), false);

		int hoehe = layout.layout(new Rectangle(0, 0, 200, 20));

		assertThat(hoehe).isZero();
		assertThat(layout.getHeight()).isZero();
		verify((XWindow) symbol).setVisible(false);
		verify((XWindow) text).setVisible(false);
		verify(inneres, never()).layout(any());
	}

	@Test
	void sichtbarLegtDasInnereLayoutAn() {
		XControl symbol = fenster();
		Layout inneres = mock(Layout.class);
		when(inneres.layout(any())).thenReturn(20);
		when(inneres.getHeight()).thenReturn(20);
		var layout = new AusblendbaresLayout(inneres, List.of(symbol), true);

		assertThat(layout.layout(new Rectangle(0, 0, 200, 20))).isEqualTo(20);
		assertThat(layout.getHeight()).isEqualTo(20);
		verify((XWindow) symbol).setVisible(true);
	}

	@Test
	void setSichtbarMeldetNurEchteAenderung() {
		var layout = new AusblendbaresLayout(mock(Layout.class), List.of(), false);

		assertThat(layout.setSichtbar(false)).isFalse();
		assertThat(layout.setSichtbar(true)).isTrue();
		assertThat(layout.setSichtbar(true)).isFalse();
	}

	private static XControl fenster() {
		return mock(XControl.class, withSettings().extraInterfaces(XWindow.class));
	}
}
