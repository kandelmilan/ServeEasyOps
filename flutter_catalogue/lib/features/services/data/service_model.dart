import '../domain/service.dart';

class ServiceModel {
  const ServiceModel({
    required this.id,
    required this.name,
    required this.description,
    required this.price,
    required this.active,
  });

  final String id;
  final String name;
  final String description;
  final double price;
  final bool active;

  factory ServiceModel.fromJson(Map<String, dynamic> json) => ServiceModel(
    id: json['id'] as String,
    name: json['name'] as String,
    description: json['description'] as String? ?? '',
    price: (json['price'] as num).toDouble(),
    active: json['active'] as bool,
  );

  Service toEntity() => Service(
    id: id,
    name: name,
    description: description,
    price: price,
    active: active,
  );
}
