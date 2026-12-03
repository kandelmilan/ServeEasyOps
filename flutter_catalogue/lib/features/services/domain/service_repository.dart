import 'service.dart';

abstract class ServiceRepository {
  Future<ServicePage> list({required String query, required int page});
  Future<Service> get(String id);
  Future<Service> create({
    required String name,
    required String description,
    required double price,
  });
  Future<Service> update(
    String id, {
    required String name,
    required String description,
    required double price,
  });
  Future<Service> setActive(String id, bool active);
}
