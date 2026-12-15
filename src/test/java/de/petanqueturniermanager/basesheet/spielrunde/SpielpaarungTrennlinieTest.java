/*
 * Erstellung 2026 / Michael Massee
 */
package de.petanqueturniermanager.basesheet.spielrunde;

import static de.petanqueturniermanager.helper.cellvalue.properties.ICommonProperties.TABLE_BORDER2;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.sun.star.sheet.XSpreadsheet;
import com.sun.star.table.BorderLineStyle;
import com.sun.star.table.TableBorder2;

import de.petanqueturniermanager.helper.position.RangePosition;
import de.petanqueturniermanager.helper.sheet.SheetHelper;

class SpielpaarungTrennlinieTest {

	private static final int ERSTE_ZEILE = 0;
	private static final int LETZTE_ZEILE = 10;
	private static final int DUENN = 10;
	private static final int DICK = 60;

	private final SheetHelper sheetHelper = mock(SheetHelper.class);
	private final XSpreadsheet sheet = mock(XSpreadsheet.class);

	@Test
	void duenneLinieZwischenErstenSpaltenUndDickeLinieVorTeamA() {
		SpielpaarungTrennlinie.setzen(sheetHelper, sheet, 0, 2, ERSTE_ZEILE, LETZTE_ZEILE);

		List<Aufruf> aufrufe = aufrufe(3);
		assertThat(aufrufe.get(0)).isEqualTo(new Aufruf(0, Seite.RECHTS, DUENN));
		assertThat(aufrufe.get(1)).isEqualTo(new Aufruf(1, Seite.RECHTS, DICK));
		assertThat(aufrufe.get(2)).isEqualTo(new Aufruf(2, Seite.LINKS, DICK));
	}

	@Test
	void ohneZwischenspalteNurDickeLinieVorTeamA() {
		SpielpaarungTrennlinie.setzen(sheetHelper, sheet, 0, 1, ERSTE_ZEILE, LETZTE_ZEILE);

		assertThat(aufrufe(2)).containsExactly(new Aufruf(0, Seite.RECHTS, DICK), new Aufruf(1, Seite.LINKS, DICK));
	}

	@Test
	void teamALinksDerErstenSpalteIstUngueltig() {
		assertThatThrownBy(() -> SpielpaarungTrennlinie.setzen(sheetHelper, sheet, 2, 2, ERSTE_ZEILE, LETZTE_ZEILE))
				.isInstanceOf(IllegalArgumentException.class);
	}

	private List<Aufruf> aufrufe(int anzahl) {
		ArgumentCaptor<RangePosition> bereiche = ArgumentCaptor.forClass(RangePosition.class);
		ArgumentCaptor<Object> rahmen = ArgumentCaptor.forClass(Object.class);
		verify(sheetHelper, times(anzahl)).setPropertyInRange(any(), bereiche.capture(),
				eq(TABLE_BORDER2), rahmen.capture());
		return IntStream.range(0, anzahl)
				.mapToObj(i -> Aufruf.aus(bereiche.getAllValues().get(i), (TableBorder2) rahmen.getAllValues().get(i)))
				.toList();
	}

	private enum Seite {
		LINKS, RECHTS
	}

	/** Eine gesetzte senkrechte Linie; alle übrigen Linien müssen unverändert bleiben (nicht gültig). */
	private record Aufruf(int spalte, Seite seite, int linienBreite) {

		static Aufruf aus(RangePosition bereich, TableBorder2 rahmen) {
			assertThat(bereich.getStartSpalte()).isEqualTo(bereich.getEndeSpalte());
			assertThat(bereich.getStartZeile()).isEqualTo(ERSTE_ZEILE);
			assertThat(bereich.getEndeZeile()).isEqualTo(LETZTE_ZEILE);
			assertThat(rahmen.IsTopLineValid || rahmen.IsBottomLineValid || rahmen.IsHorizontalLineValid
					|| rahmen.IsVerticalLineValid).as("nur eine senkrechte Außenlinie").isFalse();
			assertThat(rahmen.IsLeftLineValid ^ rahmen.IsRightLineValid).isTrue();
			var linie = rahmen.IsLeftLineValid ? rahmen.LeftLine : rahmen.RightLine;
			assertThat(linie.LineStyle).isEqualTo(BorderLineStyle.SOLID);
			int breite = linie.LineWidth == 0 ? linie.OuterLineWidth : linie.LineWidth;
			return new Aufruf(bereich.getStartSpalte(), rahmen.IsLeftLineValid ? Seite.LINKS : Seite.RECHTS, breite);
		}
	}
}
