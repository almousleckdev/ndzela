import 'package:driver/core/money/money.dart';
import 'package:driver/features/payments/data/arrears_dto.dart';
import 'package:driver/features/payments/domain/arrears_summary.dart';
import 'package:driver/features/payments/domain/payment_option.dart';
import 'package:flutter_test/flutter_test.dart';

import 'support/fakes.dart';
import 'support/phone_view.dart';

const _unlock = 'Réglez tout, loyer d’hier compris, pour débloquer votre charge gratuite.';

ArrearsSummary _openRent({required bool unlocks}) => ArrearsSummary(
  unpaidDays: 0,
  total: const Money(0, 'XAF'),
  options: const [PaymentOption(days: 1, amount: Money(23000, 'XAF'))],
  unlocksFreeCharge: unlocks,
);

void main() {
  test('the server flag is read, and is off when an older server omits it', () {
    final json = {'unpaidDays': 0, 'totalDue': 0, 'currency': 'XAF'};

    expect(ArrearsDto.fromJson(json).toDomain().unlocksFreeCharge, isFalse);
    expect(
      ArrearsDto.fromJson({...json, 'unlocksFreeCharge': true})
          .toDomain()
          .unlocksFreeCharge,
      isTrue,
    );
  });

  testWidgets('home and payment say that paying unlocks the free charge', (
    tester,
  ) async {
    usePhone(tester);
    final backend = FakeBackend(signedIn: true, arrears: _openRent(unlocks: true));
    await tester.pumpWidget(appWith(backend));
    await tester.pumpAndSettle();

    expect(find.text(_unlock), findsOneWidget);
    await tester.tap(find.text('Payer mon loyer'));
    await tester.pumpAndSettle();

    expect(find.text(_unlock), findsOneWidget);
  });

  testWidgets('an ordinary open rent says nothing about a free charge', (
    tester,
  ) async {
    usePhone(tester);
    final backend = FakeBackend(signedIn: true, arrears: _openRent(unlocks: false));
    await tester.pumpWidget(appWith(backend));
    await tester.pumpAndSettle();

    expect(find.text(_unlock), findsNothing);
  });
}
