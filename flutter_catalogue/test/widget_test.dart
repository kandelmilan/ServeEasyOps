import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_catalogue/core/native_bridge.dart';
import 'package:flutter_catalogue/main.dart';
import 'package:flutter_catalogue/features/services/domain/service.dart';
import 'package:flutter_catalogue/features/services/domain/service_repository.dart';
import 'package:flutter_catalogue/features/services/presentation/catalogue_screen.dart';
import 'package:flutter_catalogue/features/services/presentation/service_form_screen.dart';
import 'package:flutter_catalogue/features/services/presentation/service_providers.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

class TestSessionController extends SessionController {
  @override
  CatalogueSession build() => const CatalogueSession(
    token: 'test',
    baseUrl: 'http://localhost/',
    role: 'ADMIN',
  );
}

class FakeServiceRepository implements ServiceRepository {
  @override
  Future<ServicePage> list({required String query, required int page}) async =>
      ServicePage(
        items: query.isEmpty
            ? [
                const Service(
                  id: '1',
                  name: 'AC Repair',
                  description: 'Repair',
                  price: 1000,
                  active: true,
                ),
              ]
            : [],
        page: page,
        totalPages: 1,
      );

  @override
  Future<Service> get(String id) async => const Service(
    id: '1',
    name: 'AC Repair',
    description: 'Repair',
    price: 1000,
    active: true,
  );

  @override
  Future<Service> create({
    required String name,
    required String description,
    required double price,
  }) => throw UnimplementedError();
  @override
  Future<Service> update(
    String id, {
    required String name,
    required String description,
    required double price,
  }) => throw UnimplementedError();
  @override
  Future<Service> setActive(String id, bool active) =>
      throw UnimplementedError();
}

void main() {
  testWidgets('shows standalone sign in without an Android host', (
    tester,
  ) async {
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(NativeBridge.channel, (_) async => null);
    await tester.pumpWidget(const ProviderScope(child: CatalogueApp()));
    await tester.pumpAndSettle();
    expect(find.text('Service catalogue sign in'), findsOneWidget);
    TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        .setMockMethodCallHandler(NativeBridge.channel, null);
  });

  testWidgets('shows services and an empty search result', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionProvider.overrideWith(TestSessionController.new),
          serviceRepositoryProvider.overrideWithValue(FakeServiceRepository()),
        ],
        child: const MaterialApp(home: CatalogueScreen()),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('AC Repair'), findsOneWidget);

    await tester.enterText(find.byType(TextField), 'missing');
    await tester.pumpAndSettle();
    expect(find.text('No services found'), findsOneWidget);
  });

  testWidgets('rejects an invalid service price before saving', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionProvider.overrideWith(TestSessionController.new),
          serviceRepositoryProvider.overrideWithValue(FakeServiceRepository()),
        ],
        child: const MaterialApp(home: ServiceFormScreen()),
      ),
    );
    await tester.enterText(find.byType(TextFormField).at(0), 'New service');
    await tester.enterText(find.byType(TextFormField).at(2), '-5');
    await tester.tap(find.text('Save service'));
    await tester.pump();
    expect(find.text('Enter a valid price'), findsOneWidget);
  });

  testWidgets('shows live host connection and pending booking state', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          sessionProvider.overrideWith(TestSessionController.new),
          serviceRepositoryProvider.overrideWithValue(FakeServiceRepository()),
          hostStatusProvider.overrideWith((ref) => Stream.value(
            const HostStatus(connected: false, pending: 2),
          )),
        ],
        child: const MaterialApp(home: CatalogueScreen()),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.textContaining('Device is offline'), findsOneWidget);
    expect(find.text('2 booking changes waiting to sync'), findsOneWidget);
  });
}
